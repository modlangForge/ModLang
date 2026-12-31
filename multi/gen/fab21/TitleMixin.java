package hooks.fab21.mixin;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ml.fab21.ModLang;
@Mixin(value=TitleScreen.class,remap=false)
abstract class TitleMixin extends Screen{
 protected TitleMixin(){super(Component.literal("ModLang"));}
 @Inject(method="method_25426",at=@At("RETURN"))
 private void ml$init(CallbackInfo ci){
  var shortcut=Button.builder(Component.literal("ModLang"),b->Minecraft.getInstance().setScreen(ModLang.panel(this))).bounds(6,6,58,16).build();
  shortcut.setAlpha(0.68f);
  addRenderableWidget(shortcut);
  ModLang.onTitle();
 }
}
