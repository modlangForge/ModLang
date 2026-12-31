package hooks.forge20.mixin;

import java.util.*;
import ml.forge20.Cache;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=ClientLanguage.class, remap=false)
abstract class ClientLanguageMixin {
    @Inject(method="m_264420_",at=@At("RETURN"))
    private static void modlang$load(ResourceManager rm,List<String> codes,boolean bidi,CallbackInfoReturnable<ClientLanguage> result) {
        if(!codes.isEmpty()) Cache.prepare(rm,codes.get(codes.size()-1),result.getReturnValue());
    }

}
