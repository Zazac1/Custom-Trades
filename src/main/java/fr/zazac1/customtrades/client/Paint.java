package fr.zazac1.customtrades.client;

import static fr.zazac1.customtrades.Library.*;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.input.*;
import java.util.*;
import java.nio.file.*;

final class Paint extends Ui {
    final Editor ed;
    int color=0xff8945b5,zoom,ox,oy,gridX,gridY,cell,side,last=-1;
    boolean picker,inherit;
    String hex="8945B5";
    final Deque<Map<Integer,Integer>> undo=new ArrayDeque<>();
    final int[] palette={0xff134055,0xff126078,0xff8945b5,0xffefb9ff,0xffffc654,0xffc74537,0xff489659,0xffe6f4fa,0xff382f38,0};
    Paint(Editor ed){super(ed);this.ed=ed;}
    void snapshot(){undo.push(new TreeMap<>(ed.job.pixels));if(undo.size()>64)undo.removeLast();}
    void restore(){if(!undo.isEmpty()){ed.job.pixels=undo.pop();last=-1;update();}}
    void choose(int c){color=c;picker=false;hex=String.format("%06X",c&0xffffff);update();}
    void clampOrigin(){ox=Math.clamp(ox,0,64-side);oy=Math.clamp(oy,0,64-side);}
    void zoomBy(int d,int x,int y){
        int next=Math.clamp(zoom+d,0,3);
        ox+=x-(x*(64>>next)/side);oy+=y-(y*(64>>next)/side);
        zoom=next;last=-1;update();
    }
    void layout(){
        Job j=ed.job;Skins.show(j);
        side=64>>zoom;clampOrigin();
        int step=Math.clamp(Math.min((height-67)/64,(width-156)/64),2,6),size=64*step;
        int x=(width-size-142)/2,y=(height-size)/2-8,r=x+size+8;
        gridX=x;gridY=y;cell=size/side;
        center(t("Éditeur de texture","Texture editor")+" · 64 × 64",width/2,7,GOLD,width-12);
        if(!j.base.isEmpty()&&y>=35)center(t("✕ Masquer · Maj + clic pour restaurer","✕ Hide · Shift + click to restore"),width/2,20,MUTED,width-12);
        back.add(g->{
            for(int i=0;i<16;i++)for(int k=0;k<16;k++){
                int a=x+i*size/16,b=y+k*size/16;
                g.fill(a,b,a+size/16,b+size/16,(i+k)%2==0?0xff434751:0xff2a2d36);
            }
            g.blit(GuiPipeline.TEXTURED,Skins.EDIT,x,y,ox,oy,size,size,side,side,64,64);
            int key=key(g.mouseX(),g.mouseY());
            if(key>=0){
                int a=key%64,b=key/64;
                g.outline(x+(a-ox)*cell,y+(b-oy)*cell,cell,cell,WHITE);
                g.centeredText(font,a+", "+b,x+size/2,y+size+6,WHITE);
            }
        });
        portrait(j,ed.types.get(ed.variant),ed.tier,r,y-8,134,size-59);
        int row=y+size-65;
        for(int i=0;i<10;i++){
            int px=r+i%5*27,py=row+i/5*21,c=palette[i];
            var b=btn(c==0?"✕":"",px,py,25,20,()->choose(c));
            tip(b,c==0?t("Gomme · Maj + clic restaure la base","Erase · Shift + click restores the base"):String.format("#%06X",c&0xffffff));
            front.add(g->{g.fill(px+4,py+4,px+21,py+16,c);if(color==c)g.outline(px,py,25,20,GOLD);});
        }
        int fy=row+44;
        text("#",r,fy+4,WHITE,8);
        var input=field(hex,r+9,fy,65,v->{
            hex=v;
            if(valid()){color=0xff000000|Integer.parseInt(v.replace("#",""),16);picker=false;}
        });
        input.setMaxLength(7);
        front.add(g->{g.fill(r+77,fy,r+94,fy+16,color);g.outline(r+77,fy,17,16,valid()?WHITE:WARN);});
        btn("−",r+96,fy-1,18,18,()->zoomBy(-1,side/2,side/2)).active=zoom>0;
        btn("+",r+116,fy-1,18,18,()->zoomBy(1,side/2,side/2)).active=zoom<3;
        center("×"+(1<<zoom)+" · "+t("Molette / flèches","Wheel / arrows"),r+67,y+size+6,MUTED,134);
        int bw=Math.min(100,(width-16)/4),fx=width/2-2*bw;
        btn((picker?"§e":"")+t("Pipette","Pick"),fx,height-28,bw-2,20,()->{picker=!picker;update();});
        undoButton=btn(t("Annuler","Undo"),fx+bw,height-28,bw-2,20,this::restore);
        tip(undoButton,"Ctrl + Z");undoButton.active=!undo.isEmpty();
        btn(t("Réinitialiser","Reset"),fx+2*bw,height-28,bw-2,20,()->{snapshot();j.pixels.clear();update();});
        btn(t("Terminé","Done"),fx+3*bw,height-28,bw-2,20,this::onClose);
    }
    Button undoButton;
    boolean valid(){return hex.matches("#?[a-fA-F0-9]{6}");}
    int key(double x,double y){
        if(x<gridX||y<gridY||x>=gridX+side*cell||y>=gridY+side*cell)return -1;
        return ox+(int)(x-gridX)/cell+64*(oy+(int)(y-gridY)/cell);
    }
    public boolean mouseScrolled(double x,double y,double dx,double dy){
        int k=key(x,y);if(k<0)return false;
        zoomBy((int)Math.signum(dy),k%64-ox,k/64-oy);return true;
    }
    public boolean keyPressed(KeyEvent e){
        if(e.shortcutKey()=='z'&&e.hasControlDownWithQuirk()){restore();return true;}
        if(!(getFocused() instanceof EditBox)&&(e.isRight()||e.isLeft()||e.isUp()||e.isDown())){
            if(e.isRight())ox++;else if(e.isLeft())ox--;else if(e.isDown())oy++;else oy--;
            update();return true;
        }
        return super.keyPressed(e);
    }
    void stroke(int k){
        if(last<0)last=k;
        int x=last%64,y=last/64,dx=k%64-x,dy=k/64-y,n=Math.max(1,Math.max(Math.abs(dx),Math.abs(dy)));
        for(int i=0;i<=n;i++){
            int p=x+Math.round((float)i*dx/n)+64*(y+Math.round((float)i*dy/n));
            if(inherit||color==0&&ed.job.base.isEmpty())ed.job.pixels.remove(p);else ed.job.pixels.put(p,color);
        }
        last=k;Skins.show(ed.job);
    }
    public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        int k=key(e.x(),e.y());last=-1;
        if(k<0)return super.mouseClicked(e,twice);
        setFocused(null);
        if(picker||e.isRightMouse())choose(Skins.sample(ed.job,k));
        else if(e.isLeftMouse()&&(valid()||e.hasShiftDown())){inherit=e.hasShiftDown();snapshot();undoButton.active=true;stroke(k);}
        return true;
    }
    public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        int k=key(e.x(),e.y());
        if(e.isLeftMouse()&&last>=0){if(k>=0)stroke(k);else last=-1;return true;}
        return super.mouseDragged(e,dx,dy);
    }
    public boolean mouseReleased(MouseButtonEvent e){last=-1;return super.mouseReleased(e);}
}

final class OverlayFiles extends Ui {
    final Editor ed;
    int page;
    Job preview;
    Path selected;
    OverlayFiles(Editor ed){super(ed);this.ed=ed;}
    void layout(){
        int w=Math.min(340,width-16),x=(width-w)/2;
        center("config/customtrades/",width/2,10,GOLD,w);
        center("PNG · RGBA · 64 × 64 · ≤ 128 KiB",width/2,25,MUTED,w);
        if(preview!=null){
            Skins.show(preview);
            portrait(preview,ed.types.get(ed.variant),ed.tier,x,39,w,height-128);
            center(selected.getFileName().toString(),width/2,height-85,WHITE,w);
            center(t("Remplacer le calque du brouillon ?","Replace the draft overlay?"),width/2,height-66,WARN,w);
            footer(()->{ed.job.pixels=preview.pixels;ed.note="";open(ed);},t("Importer","Import"));
            return;
        }
        try{
            Files.createDirectories(ROOT);
            try(var files=Files.list(ROOT)){
                var all=files.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&p.toString().toLowerCase(Locale.ROOT).endsWith(".png")).sorted().toList();
                int count=Math.max(1,(height-95)/22);
                page=Math.min(page,Math.max(0,(all.size()-1)/count));
                for(int i=0;i<count&&i+page*count<all.size();i++){
                    Path p=all.get(i+page*count);
                    btn(p.getFileName().toString(),x,42+i*22,w,20,()->{
                        try{var pixels=Skins.readOverlay(p);selected=p;preview=ed.job.copy();preview.pixels=pixels;note="";update();}
                        catch(Exception ex){fail(new IllegalArgumentException("png"));}
                    });
                }
                if(all.isEmpty())center(t("Placez vos PNG ici, puis rouvrez la liste.","Add PNGs here and reopen the list."),width/2,65,WHITE,w);
                btn("<",x,height-27,24,20,()->{page--;update();}).active=page>0;
                btn(">",x+w-24,height-27,24,20,()->{page++;update();}).active=(page+1)*count<all.size();
            }
        }catch(Exception e){fail(e);}
        btn(backText(),width/2-60,height-27,120,20,this::onClose);
    }
    public void onClose(){if(preview!=null){preview=null;update();}else super.onClose();}
}
