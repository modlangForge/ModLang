const fs=require('fs'),p=require('path'),run=(cmd,args)=>require('child_process').execFileSync(cmd,args,{stdio:'inherit'})
process.chdir(__dirname)
const dir='stage',root=process.env.USERPROFILE+'/curseforge/minecraft/Install/libraries',write=(f,s)=>{fs.mkdirSync(p.dirname(f),{recursive:true});fs.writeFileSync(f,s)}
fs.cpSync('../resources',dir,{recursive:true})
fs.cpSync('../build/classes/modlang',dir+'/modlang',{recursive:true})
for(const a of ['fab20','fab21','forge20','forge21','v261','v262','v264']){
 const src=a.startsWith('v')||a==='forge21'?'classes/':'out/'
 fs.cpSync(src+a+'/ml/'+a,dir+'/ml/'+a,{recursive:true,filter:f=>p.basename(f)!=='mixin'})
 fs.cpSync(src+a+'/hooks/'+a+'/mixin',dir+'/hooks/'+a+'/mixin',{recursive:true})
}
let deps=fs.readFileSync('../build/cp','utf8')+';'+root+'/net/minecraftforge/javafmllanguage/1.20.1-47.4.20/javafmllanguage-1.20.1-47.4.20.jar'
write('neo.args','--release 21 -proc:none -cp "stage;'+deps.replaceAll('\\','/')+'" -d stage ClientLanguageMixin.java')
write('ClientLanguageMixin.java',fs.readFileSync('../src/modlang/ClientLanguageMixin.java','utf8').replace('package modlang.mixin;','package hooks.neo21.mixin;'))
run('javac',['@neo.args'])
write('Entry.java','package ml; @net.minecraftforge.fml.common.Mod("modlang") public class Entry {public Entry(){}}')
write('compile.args','--release 17 -proc:none -cp "'+deps.replaceAll('\\','/')+'" -d stage Select.java Entry.java')
run('javac',['@compile.args'])
write('stage/pack.mcmeta',"{\"pack\":{\"description\":\"ModLang\",\"pack_format\":15,\"supported_formats\":[15,104],\"min_format\":15,\"max_format\":104}}")
write('stage/fabric.mod.json',JSON.stringify({schemaVersion:1,id:'modlang',version:'0.5.1',name:'ModLang',environment:'client',license:'All-Rights-Reserved',mixins:['modlang.bridge.json'],depends:{fabricloader:'>=0.16.10',minecraft:['1.20.1','1.21.1','1.21','26.1.x','26.2','26.3','26.4.x']}}))
write('stage/modlang.bridge.json',JSON.stringify({minVersion:'0.8',required:true,package:'hooks',plugin:'ml.Select',compatibilityLevel:'JAVA_17',injectors:{defaultRequire:1}}))
write('stage/META-INF/mods.toml',`modLoader="javafml"
loaderVersion="[47,)"
license="All Rights Reserved"
[[mods]]
modId="modlang"
version="0.5.1"
displayName="ModLang"
displayTest="IGNORE_ALL_VERSION"
[[dependencies.modlang]]
modId="minecraft"
mandatory=true
versionRange="[1.20.1],[1.21.1],[26.1,26.5)"
ordering="NONE"
side="CLIENT"
`)
write('stage/META-INF/neoforge.mods.toml',fs.readFileSync('../resources/META-INF/neoforge.mods.toml','utf8').replace('0.5.0','0.5.1').replace('modlang.mixins.json','modlang.bridge.json').replace('[21.1.249,21.2)','[21.1.249,21.2),[26.1,26.5)').replace('[1.21.1]','[1.21.1],[26.1,26.5)'))
write('universal.mf','Manifest-Version: 1.0\nMixinConfigs: modlang.bridge.json\n\n')
run('jar',['--create','--no-compress','--file','ModLang-Universal-0.5.1.jar','--manifest','universal.mf','-C','stage','.'])


