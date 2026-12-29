package fr.zazac1.customtrades.mixin.client;

import fr.zazac1.customtrades.client.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={TitleScreen.class,PauseScreen.class},priority=800)
abstract class Entry extends Screen {
    Entry(Component c){super(c);}
    @Inject(method="init",at=@At("TAIL"))
    private void customtrades$entry(CallbackInfo ci){
        boolean title=(Object)this instanceof TitleScreen;
        if(title?FabricLoader.getInstance().isModLoaded("modmenu"):!TradesClient.canEdit())return;
        int x=width-28,y=height-(title?40:28);
        for(var child:children())if(child instanceof AbstractWidget w&&w.getX()<x+20&&w.getRight()>x&&w.getY()<=y+20&&w.getWidth()==20)
            y=Math.min(y,w.getY()-24);
        if(y<0)y=4;
        var b=Button.builder(Component.empty(),ignored->minecraft.gui.setScreen(TradesClient.open(this)))
            .bounds(x,y,20,20).tooltip(Tooltip.create(Component.literal("Custom Trades"))).build();
        addRenderableWidget(b);
        ((Decor)(Object)this).customtrades$renderables().add(g->g.item(Ui.simple("minecraft:emerald"),b.getX()+2,b.getY()+2));
    }
}
