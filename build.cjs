const fs=require('fs'),path=require('path'),{execFileSync:run}=require('child_process')
process.chdir(__dirname)
const root=(process.env.MC_INSTALL||require('os').homedir()+'/curseforge/minecraft/Install').replaceAll('\\','/'),lib=root+'/libraries',neo='21.1.269',v='neoforge-'+neo
const json=id=>JSON.parse(fs.readFileSync(root+'/versions/'+id+'/'+id+'.json'))
const vanilla=json('1.21.1'),loader=json(v)
const files=new Map()
for(const item of [...loader.libraries,...vanilla.libraries]){
 const p=item.downloads?.artifact?.path
 if(!p||!fs.existsSync(lib+'/'+p)||/natives-/.test(p)&&!p.endsWith('natives-windows.jar'))continue
 const k=item.name.split(':').filter((_,i)=>i!==2).join(':')
 if(!files.has(k))files.set(k,lib+'/'+p)
}
const prefix=lib+'/net/neoforged/neoforge/'+neo+'/neoforge-'+neo, mc=lib+'/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430'
const cp=[prefix+'-client.jar',prefix+'-universal.jar',mc+'-srg.jar',...files.values()].join(path.delimiter)
const args=(name,list)=>{fs.writeFileSync(name,list.map(x=>'"'+x.replaceAll('\\','/')+'"').join('\n'));return '@'+name}
fs.mkdirSync('build/classes',{recursive:true})
fs.writeFileSync('build/cp',cp)
const sources=fs.readdirSync('src/modlang').filter(x=>x.endsWith('.java')).map(x=>'src/modlang/'+x)
for(const f of sources)fs.writeFileSync(f,fs.readFileSync(f,'utf8').replace(/^\uFEFF/,''))
run('javac',[args('build/java.args',['--release','21','-encoding','UTF-8','-proc:none','-cp',cp,'-d','build/classes',...sources])],{stdio:'inherit'})
for(const f of ['META-INF/neoforge.mods.toml','modlang.mixins.json'])fs.writeFileSync('resources/'+f,fs.readFileSync('resources/'+f,'utf8').replace(/^\uFEFF/,''))
run('jar',['--create','--no-compress','--file','ModLang-1.21.1-NeoForge-0.5.0.jar','-C','build/classes','.','-C','resources','.'],{stdio:'inherit'})


