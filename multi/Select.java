package ml;
import java.util.*;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;
public final class Select implements IMixinConfigPlugin {
 public void onLoad(String name){}
 public String getRefMapperConfig(){return null;}
 public boolean shouldApplyMixin(String target,String mixin){return true;}
 public void acceptTargets(Set<String> mine,Set<String> others){}
 public void preApply(String target,ClassNode node,String mixin,IMixinInfo info){}
 public void postApply(String target,ClassNode node,String mixin,IMixinInfo info){}
 public List<String> getMixins(){
    String which="forge20";
    try{
      Class<?> api=Class.forName("net.fabricmc.loader.api.FabricLoader");
      Object loader=api.getMethod("getInstance").invoke(null);
      Object container=((Optional<?>)api.getMethod("getModContainer",String.class).invoke(loader,"minecraft")).orElseThrow();
      Object meta=Class.forName("net.fabricmc.loader.api.ModContainer").getMethod("getMetadata").invoke(container);
      String v=Class.forName("net.fabricmc.loader.api.metadata.ModMetadata").getMethod("getVersion").invoke(meta).toString();
      which=v.startsWith("1.20")?"fab20":v.startsWith("1.21")?"fab21":v.startsWith("26.1")?"v261":v.startsWith("26.4")?"v264":"v262";
    }catch(ClassNotFoundException ex){
      for(String kind:List.of("neoforged","minecraftforge")){
        try{
          var type=Class.forName("net."+kind+".fml.loading.FMLLoader");
          Object info;
          try{info=type.getMethod("versionInfo").invoke(null);}
          catch(NoSuchMethodException newer){info=type.getMethod("getVersionInfo").invoke(type.getMethod("getCurrent").invoke(null));}
          String v=String.valueOf(info.getClass().getMethod("mcVersion").invoke(info));
          System.out.println("ModLang "+kind+" "+v);
          if(v.startsWith("1.21")&&kind.equals("neoforged"))return List.of("neo21.mixin.ClientLanguageMixin");
          String id=v.startsWith("1.20")?"forge20":v.startsWith("1.21")?"forge21":v.startsWith("26.1")?"v261":v.startsWith("26.4")?"v264":"v262";
          return List.of(id+".mixin.ClientLanguageMixin",id+".mixin.TitleMixin");
        }catch(ClassNotFoundException absent){}catch(Exception bad){System.out.println("ModLang loader "+bad);}
      }

      var provider=org.spongepowered.asm.service.MixinService.getService().getBytecodeProvider();
      try{
        var gfx=provider.getClassNode("net.minecraft.client.gui.GuiGraphicsExtractor",false);
        var gui=provider.getClassNode("net.minecraft.client.gui.Gui",false);
        var screen=provider.getClassNode("net.minecraft.client.gui.screens.Screen",false);
        which=screen.methods.stream().anyMatch(m->m.name.equals("extractRenderState")&&m.desc.endsWith("Extractor;)V"))?"v264":
            gui.methods.stream().anyMatch(m->m.name.equals("setScreen"))?"v262":"v261";
      }catch(Exception old){
        try{
          var id=provider.getClassNode("net.minecraft.resources.ResourceLocation",false);
          if(id.methods.stream().anyMatch(m->m.name.equals("fromNamespaceAndPath")))return List.of("neo21.mixin.ClientLanguageMixin");
          if(id.methods.stream().anyMatch(m->m.name.equals("m_339182_")))which="forge21";
        }catch(Exception ignored){}
      }
    }catch(Exception e){throw new IllegalStateException(e);}
    System.out.println("ModLang adapter "+which);
    return List.of(which+".mixin.ClientLanguageMixin",which+".mixin.TitleMixin");
 }
}

