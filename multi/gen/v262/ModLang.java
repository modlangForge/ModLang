package ml.v262;

import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;









public final class ModLang {
    public static Screen panel(Screen title){return new Panel(title);}
    public static void onTitle(){if(Cache.auto()&&!Cache.current.missing().isEmpty()&&Cache.started.add(Cache.current.code()))Cache.startup();}
    static final class Guide extends Screen {
        final Screen parent;
        final int page;
        static final String[][] STEPS={
            {"Elegí tu idioma","En Opciones → Idioma, elegí español (España, México o Argentina), francés, alemán, italiano o portugués de Brasil.","ModLang busca textos en inglés. Volvé al menú principal y abrí ModLang."},
            {"Iniciá la traducción","Dejá Traducciones en sí y pulsá Traducir y activar pack. ModLang revisará tu caché y consultará la de la comunidad.","Si faltan textos, el motor los traduce en tu PC. La primera descarga por idioma ocupa entre 65 y 151 MB."},
            {"Comprobá el resultado","Esperá el mensaje Pack activo. Podés comprobar que ModLang-Auto esté seleccionado en Opciones → Paquetes de recursos.","El contador se actualiza al recargar el pack. Si quedan pendientes, podés exportarlos para revisarlos en la web."},
            {"Elegí qué compartir","Aportar ahora envía traducciones nuevas a la caché pública. Autoaporte lo hace después de traducir. Dejalo en no si preferís decidir cada vez.","No compartas contenido privado. Consultar al iniciar busca pendientes al abrir el juego."}
        };
        Guide(Screen parent,int page){
            super(Component.literal("Guía de ModLang"));
            this.parent=parent;this.page=page;
        }
        @Override protected void init(){
            int y=height/2+73;
            addRenderableWidget(Button.builder(Component.literal(page==0?"Volver":"Anterior"),b->{
                if(page==0)onClose();else minecraft.gui.setScreen(new Guide(parent,page-1));
            }).bounds(width/2-134,y,127,20).build());
            addRenderableWidget(Button.builder(Component.literal(page==STEPS.length-1?"Listo":"Siguiente →"),b->{
                if(page==STEPS.length-1)onClose();else minecraft.gui.setScreen(new Guide(parent,page+1));
            }).bounds(width/2+7,y,127,20).build());
        }
        @Override public void onClose(){minecraft.gui.setScreen(parent);}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float delta){
            super.extractRenderState(g,x,y,delta);
            int cx=width/2,cy=height/2;
            g.fill(cx-136,cy-98,cx+136,cy+64,0xFF191827);
            g.outline(cx-136,cy-98,272,162,0xFF9982C2);
            g.centeredText(font,"ModLang  ·  "+(page+1)+" / "+STEPS.length,cx,cy-86,0xFFC3A5FF);
            g.centeredText(font,STEPS[page][0],cx,cy-68,0xFFAAEFD4);
            int line=cy-46;
            for(int n=1;n<=2;n++){
                for(var part:font.split(Component.literal(STEPS[page][n]),244)){
                    g.text(font,part,cx-122,line,n==1?0xFFFFFFFF:0xFFD2CAE9);
                    line+=11;
                }
                line+=8;
            }
        }
    }

    static final class Panel extends Screen {
        final Screen back;
        Button sync,toggle,auto,export,share,donate;
        Panel(Screen back){super(Component.literal("ModLang"));this.back=back;}
        Button button(int y,String text,Runnable action){
            return addRenderableWidget(Button.builder(Component.literal(text),b->action.run()).bounds(width/2-110,y,220,20).build());
        }
        @Override protected void init(){
            int top=height/2-32;
            addRenderableWidget(Button.builder(Component.literal("Guía"),b->minecraft.gui.setScreen(new Guide(this,0))).bounds(width/2+68,top-66,42,16).build());
            sync=button(top,"Traducir y activar pack",Cache::sync);
            toggle=button(top+24,"",()->{Cache.toggle();refresh();});
            auto=button(top+48,"",()->{Cache.flag("auto.flag",!Cache.auto());refresh();});
            share=button(top+72,"Aportar ahora",Engine::contribute);
            share.setWidth(92);
            donate=button(top+72,"",()->{Cache.flag("donate.flag",!Cache.sharing());refresh();});
            donate.setWidth(125);donate.setX(width/2-15);
            donate.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Al activar esta opción, cada traducción online enviará los aportes pendientes a la caché pública de ModLang. Incluye los textos traducidos. No la uses con contenido privado.")));
            share.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Envía traducciones automáticas e identificadores a la caché pública de ModLang. No compartas contenido privado.")));
            sync.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Consulta ModLang y traduce los pendientes en Windows x64. Primera descarga por idioma de 65 a 151 MB.")));
            export=button(top+96,"Exportar pendientes y abrir web",Cache::export);
            export.setWidth(157);export.setMessage(Component.literal("Exportar y abrir web"));
            var backButton=button(top+96,"Volver",this::onClose);backButton.setWidth(60);backButton.setX(width/2+50);
            refresh();
        }
        void refresh(){
            donate.setMessage(Component.literal("Autoaporte: "+(Cache.sharing()?"sí":"no")));
            toggle.setMessage(Component.literal("Traducciones: "+(Cache.enabled()?"sí":"no")));
            auto.setMessage(Component.literal("Consultar al iniciar: "+(Cache.auto()?"sí":"no")));
        }
        @Override public void onClose(){minecraft.gui.setScreen(back);}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float partial){
            var state=Cache.current;
            boolean ready=!Cache.running.get();
            toggle.active=auto.active=ready;
            sync.active=ready&&Cache.enabled()&&Cache.LANGS.contains(state.code());
            donate.active=ready;share.active=sync.active;export.active=sync.active&&!state.missing().isEmpty();
            super.extractRenderState(g,x,y,partial);
            int top=height/2-32;
            g.centeredText(font,"ModLang  ·  "+state.code(),width/2,top-62,0xFFC3A5FF);
            g.centeredText(font,Cache.LANGS.contains(state.code())?"Pack · Aplicadas: "+state.applied()+"   Pendientes: "+state.missing().size():"Elige español, italiano, francés, alemán o portugués BR",width/2,top-46,0xFFAAEFD4);
            g.centeredText(font,Cache.status,width/2,top-31,0xFFFFFFBB);
            g.centeredText(font,Cache.enabled()&&Cache.LANGS.contains(state.code())?Cache.breakdown:"",width/2,top-15,0xFFCCCCDD);
        }
    }
}


