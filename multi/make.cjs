const fs=require('fs'),cp=require('child_process'),p=require('path'),run=(cmd,args)=>cp.execFileSync(cmd,args,{stdio:'inherit'}),read=f=>fs.readFileSync(f,'utf8').replace(/\r/g,''),write=(f,s)=>{fs.mkdirSync(p.dirname(f),{recursive:true});fs.writeFileSync(f,s)}
process.chdir(__dirname)
const root=process.env.USERPROFILE.replaceAll('\\','/')+'/curseforge/minecraft/Install',lib=root+'/libraries',deps=read('../build/cp').split(';').filter(x=>!x.includes('269-client')&&!x.includes('-srg.jar')&&!x.includes('269-universal'))
for(let a of process.argv.slice(2)){
const old=a.endsWith('20'),future=a.startsWith('v'),latest=a==='v264',forge=a.startsWith('forge'),v=old?'1.20.1':future?({v261:'26.1',v262:'26.2',v263:'26.3',v264:'26.4.1'})[a]:'1.21.1'
const dir='gen/'+a+'/',pkg='ml.'+a,mc=future?v+'-api.jar':old?'named20':'named'
let files=[]
function emit(name,s){s=s.replace("package "+pkg+".mixin;","package hooks."+a+".mixin;");write(dir+name+'.java',s);files.push(dir+name+'.java')}
for(const file of fs.readdirSync('../src/modlang').filter(s=>s.endsWith('.java'))){
let s=read('../src/modlang/'+file).replaceAll('modlang.',pkg+'.').replace('package modlang;', 'package '+pkg+';').replace('import '+pkg+'.Cache;', 'import '+pkg+'.Cache;')
s=s.replaceAll(pkg+'.qzz','modlang.qzz').replaceAll(pkg+'.flag','modlang.flag')
if(file==='ModLang.java'){s=s.replace('import net.minecraft.network.chat.contents.PlainTextContents;','')
s=s.replaceAll(/^import net.neoforged.*$/gm,'').replace(/@Mod\(value=[\s\S]*?    static final class Guide/,'public final class ModLang {\n    public static Screen panel(Screen title){return new Panel(title);}\n    public static void onTitle(){if(Cache.auto()&&!Cache.current.missing().isEmpty()&&Cache.started.add(Cache.current.code()))Cache.startup();}\n    static final class Guide')
}
if(file==='ClientLanguageMixin.java')s=s.replace('method="loadFrom"','method="'+(future||a==='forge21'?'loadFrom':forge?'m_264420_':'method_4675')+'"')
if(old){
s=s.replaceAll('codes.getLast()','codes.get(codes.size()-1)').replaceAll('ResourceLocation.fromNamespaceAndPath(','new ResourceLocation(').replace('"pack_format",34','"pack_format",15').replace(/Thread.ofPlatform\(\).daemon\(\)(?:.name\("ModLang-cache"\))?.start\(/g,'Tasks.start(')
.replace(/try\(var client=(HttpClient.*?\.build\(\))\)\{/g,'try{var client=$1;')
.replace(/try\(var client=(HttpClient.*?\.build\(\));\n\s*var pool=Executors.newFixedThreadPool\(3\)\)\{/,'var client=$1;try(var group=new Tasks(3)){var pool=group.pool;')
.replace('try(var pool=Executors.newFixedThreadPool(2)){','try(var group=new Tasks(2)){var pool=group.pool;')
.replace('try(var timeout=Executors.newSingleThreadScheduledExecutor();','try(var group=new Tasks(1);').replace('var alarm=timeout.schedule','var alarm=group.pool.schedule')
}
if(future){
s=s.replaceAll('net.minecraft.Util.getPlatform().openFile','java.awt.Desktop.getDesktop().open').replaceAll('net.minecraft.Util.getPlatform().openUri','java.awt.Desktop.getDesktop().browse').replaceAll('ResourceLocation','Identifier').replaceAll('GuiGraphics','GuiGraphicsExtractor').replaceAll('g.drawCenteredString','g.centeredText').replaceAll('g.drawString','g.text').replaceAll('g.renderOutline','g.outline').replaceAll('void render(','void extractRenderState(').replaceAll('super.render(','super.extractRenderState(').replace(/0x([0-9A-F]{6})\b/g,'0xFF$1').replace('"pack_format",34','"min_format",84,"max_format",104')
if(a!=='v261')s=s.replaceAll('minecraft.setScreen(','minecraft.gui.setScreen(')
if(latest)s=s.replace(/GuiGraphicsExtractor g,int x,int y,float \w+/g,'GuiGraphicsExtractor g').replace(/super.extractRenderState\(g,x,y,\w+\)/g,'super.extractRenderState(g)')
}
emit(file.slice(0,-5),s)
}
if(old)emit('Tasks','package '+pkg+'; final class Tasks implements AutoCloseable {final java.util.concurrent.ScheduledThreadPoolExecutor pool; Tasks(int n){pool=new java.util.concurrent.ScheduledThreadPoolExecutor(n);}public void close(){pool.shutdownNow();}static void start(Runnable r){var t=new Thread(r,"ModLang");t.setDaemon(true);t.start();}}')
let mix=read('Title.txt').replaceAll('PACKAGE',pkg).replace('METHOD',future||a==='forge21'?'init':forge?'m_7856_':'method_25426')
if(future&&a!=='v261')mix=mix.replace('getInstance().setScreen','getInstance().gui.setScreen')
emit('TitleMixin',mix)
const flags=['--release',old?'17':'21','-encoding','UTF-8','-proc:none','-cp', [mc,'blaze.jar',...deps].join(';'),'-d','classes/'+a,...files]
write(a+'.args',flags.map(x=>'"'+x+'"').join('\n'))
run('javac',['@'+a+'.args'])
if(!future&&a!=='forge21')run('java',['-jar','tiny.jar','classes/'+a,'out/'+a,a+'.tiny','named','out',mc,'--ignoreConflicts'])
}




