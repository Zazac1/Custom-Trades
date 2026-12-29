package fr.zazac1.customtrades.client;

import fr.zazac1.customtrades.*;
import static fr.zazac1.customtrades.Library.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import java.util.*;
import java.util.function.*;
import java.nio.file.*;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.server.packs.resources.ResourceManager;
import java.io.IOException;

public final class Skins {
    static final Map<String,Identifier> active=new HashMap<>();
    static final Map<String,Identifier> thumbnails=new HashMap<>();
    static String preview="";
    static final Identifier EDIT=Trades.id("runtime/preview");
    public static Identifier lookup(String id){
        if(preview.equals(id)&&Minecraft.getInstance().gui.screen() instanceof Ui)return EDIT;
        if(Minecraft.getInstance().gui.screen() instanceof Shelf&&thumbnails.containsKey(id))return thumbnails.get(id);
        return active.get(id);
    }
    static void apply(Book book){
        active.clear();
        if(Minecraft.getInstance().level!=null)for(String id:CUSTOM)if(!book.jobs.containsKey(id)){
            Identifier empty=Trades.id("runtime/empty");
            if(!active.containsValue(empty))upload(empty,new Job(id,""));
            active.put(id,empty);
        }
        book.jobs.forEach((key,j)->{
            if(j.base.equals(key)&&j.pixels.isEmpty())return;
            Identifier id=Trades.id("runtime/"+key.replace(':','/'));
            upload(id,j);active.put(key,id);
        });
    }
    static void thumbnail(Job j){
        if(j.id.equals(j.base)&&j.pixels.isEmpty())return;
        Identifier id=Trades.id("thumbnail/"+j.id.replace(':','/'));
        upload(id,j);thumbnails.put(j.id,id);
    }
    static void show(Job j){preview=j.id;upload(EDIT,j);}
    static void upload(Identifier id,Job job){
        var pixels=new TreeMap<>(job.pixels);String base=job.base;
        Minecraft.getInstance().getTextureManager().registerProvider(id,new TextureProvider2d(){
            public TextureContents prepareState(ResourceManager rm,Identifier location)throws IOException{
                NativeImage image=new NativeImage(64,64,true);
                if(VANILLA.contains(base)){
                    Identifier src=Identifier.withDefaultNamespace("textures/entity/villager/profession/"+Identifier.parse(base).getPath()+".png");
                    try(var input=rm.open(src);var ref=NativeImage.read(input)){
                        for(int y=0;y<64;y++)for(int x=0;x<64;x++)image.setPixel(x,y,ref.getPixel(x*ref.getWidth()/64,y*ref.getHeight()/64));
                    }catch(IOException e){Trades.LOG.warn("Unavailable local skin {}",src);}
                }
                pixels.forEach((n,argb)->{if(n>=0&&n<4096)image.setPixel(n%64,n/64,argb);});
                return new TextureContents(image,null);
            }
        });
    }
    static int sample(Job j,int k){
        if(j.pixels.containsKey(k))return j.pixels.get(k);
        if(!VANILLA.contains(j.base))return 0;
        var src=Identifier.withDefaultNamespace("textures/entity/villager/profession/"+Identifier.parse(j.base).getPath()+".png");
        try(var in=Minecraft.getInstance().getResourceManager().open(src);var image=NativeImage.read(in)){
            return image.getPixel(k%64*image.getWidth()/64,k/64*image.getHeight()/64);
        }catch(IOException e){return 0;}
    }
    static Path exportOverlay(Job job)throws IOException{
        require(!job.pixels.isEmpty()&&job.pixels.values().stream().filter(c->(c>>>24)!=0).count()<4096,"png");
        Files.createDirectories(ROOT);
        Path file=ROOT.resolve("overlay-"+System.currentTimeMillis()+".png");
        try(var img=new NativeImage(64,64,true)){
            job.pixels.forEach((n,c)->img.setPixel(n%64,n/64,c));
            Path tmp=Files.createTempFile(ROOT,"overlay-",".tmp");
            try{
                img.writeToFile(tmp);
                Files.write(file,OverlayMask.encode(Files.readAllBytes(tmp),job.pixels),StandardOpenOption.CREATE_NEW);
            }finally{Files.deleteIfExists(tmp);}
            return file;
        }
    }
    static Map<Integer,Integer> readOverlay(Path file)throws IOException{
        require(file.getParent().equals(ROOT)&&Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS),"png");
        require(Files.size(file)<=131072,"png");
        byte[] raw=Files.readAllBytes(file);
        var b=java.nio.ByteBuffer.wrap(raw);
        require(b.getLong()==0x89504E470D0A1A0AL && b.getInt(16)==64 && b.getInt(20)==64 && raw[25]==6,"png");
        var map=new TreeMap<Integer,Integer>();
        try(var img=NativeImage.read(raw)){
            for(int i=0;i<4096;i++){int c=img.getPixel(i%64,i/64);if(c>>>24!=0)map.put(i,c);}
        }
        require(map.size()<4096,"png");OverlayMask.decode(raw,map);
        require(!map.isEmpty(),"png");return map;
    }
}
