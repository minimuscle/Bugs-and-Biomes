// Run from the project root. Each species is published only after its assets validate.
import {artwork,material} from './art.mjs'
import fs from 'node:fs'
import assert from 'node:assert/strict'
const base='src/main/resources/', assets=base+'assets/bugsandbiomes/',data=base+'data/bugsandbiomes/'
const catalogue=base+'bugsandbiomes-species.json',language=assets+'lang/en_us.json'
const load=file=>JSON.parse(fs.readFileSync(file,'utf8'))
const save=(file,value)=>{
  fs.mkdirSync(file.slice(0,file.lastIndexOf('/')),{recursive:true})
  fs.writeFileSync(file+'.tmp',value)
  fs.renameSync(file+'.tmp',file)
}
const json=(file,value)=>save(file,JSON.stringify(value,null,2)+'\n')
const slug=value=>value.normalize('NFD').replace(/[\u0300-\u036f’']/g,'').toLowerCase().replace(/[^a-z0-9]+/g,'_')
const groups=['Butterflies','Beetles','Moths','Spiders','Ants','Phasmids','Bees & wasps','Mantises','Odonates','Orthoptera','Scorpions','Myriapods','True bugs','Flies','Other']
const groupNames=['Butterfly','Beetle','Moth','Spider','Ant','Stick & leaf insect','Bee & wasp','Mantis','Dragonfly & damselfly','Grasshopper & cricket','Scorpion','Centipede & millipede','True bug','Fly','Other']
const lang=load(language)
const roster=fs.readFileSync('tools/wildlife/roster.tsv','utf8').trim().split('\n')
const profiles=fs.existsSync(catalogue)?load(catalogue):[]
const designs=fs.readFileSync('tools/wildlife/designs.txt','utf8').trim().split('\n')
const seen=new Map()
const limit=Number(process.argv[2]||200)
const names={ladybug:'Two-spotted Ladybug',rhinoceros_beetle:'European Rhinoceros Beetle',stag_beetle:'European Stag Beetle'}
for(const [index,line] of roster.slice(0,limit).entries()){
  const [key,dimension,label,taxon,family,habitat,rank,activityText,materials,note]=line.split('\t')
  const original=key!=='-',id=original?key:slug(label),name=names[id]||label
  if(profiles[index] && !process.env.REMAKE){
    assert.equal(profiles[index].id,id)
    seen.set(fs.readFileSync(assets+'textures/item/'+id+'.png').toString('base64'),id)
    continue
  }
  const groupIndex=groupNames.indexOf(family),group=groups[groupIndex]
  assert(group && taxon.includes(' ') && !profiles.slice(0,index).some(p=>p.id===id))
  const tier=Number(rank),biomes=habitat.split(', ').map(slug)
  const activity=activityText.startsWith('Any')?'any':/Night|Dark/.test(activityText)?'dark':'light'
  let motion=['flutter','beetle','moth','scuttle','scuttle','creep','hover','creep','dart','hop','walk','walk','walk','hover','walk'][groupIndex]
  if(/diving_beetle|giant_water_bug|diving_bell/.test(id))motion='swim'
  if(/strider|whirligig|raft_spider/.test(id))motion='skate'
  if(/glow_worm|death_feigning|ironclad|mole_cricket|weta/.test(id))motion='walk'
  if(/snail|millipede|orb_weaver/.test(id))motion='creep'
  if(/jumping_spider|froghopper/.test(id))motion='hop'
  if(/firefly/.test(id))motion='glow'
  if(/cicada|lantern_bug|hummingbird/.test(id))motion='hover'
  const size=/giant|goliath|atlas|titan|hercules|alexandra|witch|emperor/.test(id)?.66:
    /lady|weevil|cricket|ant$|fly$|glow_worm/.test(id)&&groupIndex!==0&&groupIndex!==8?.37:
    [0,2,5,8].includes(groupIndex)?.53:.46
  let requirement='open'
  if(['blue_morpho','emerald_swallowtail','green_orchid_bee','leafcutter_ant','orchid_mantis','glasswing','asian_weaver_ant'].includes(id))requirement='foliage'
  if(['hercules_beetle','acorn_weevil','stag_beetle','alpine_longhorn','violet_carpenter_bee','rhinoceros_beetle'].includes(id))requirement='wood'
  if(['cairns_birdwing','madagascan_sunset_moth'].includes(id))requirement='clear'
  if(id==='queen_alexandras_birdwing')requirement='canopy'
  if(groupIndex===8 && dimension==='overworld' && tier>1 && !['beautiful_demoiselle','wandering_glider'].includes(id))requirement='water'
  const drops=materials.split(' + ').map(slug)
  assert.equal(drops.length,2)
  const profile={id,group,dimension,biomes,tier,activity,habitat:requirement,motion,size,drops,original}
  lang['entity.bugsandbiomes.'+id]=lang['item.bugsandbiomes.'+id]=name
  lang['guide.'+id+'.taxon']=taxon
  lang['guide.'+id+'.note']=note
  lang['guide.'+id+'.habitat']=habitat
  if(!original){
    const {icon,atlas,model}=artwork(profile,designs[index-16])
    const signature=icon.toString('base64')
    assert(!seen.has(signature),id+' duplicates '+seen.get(signature))
    seen.set(signature,id)
    const item=(key,bytes)=>{
      save(assets+'textures/item/'+key+'.png',bytes)
      json(assets+'models/item/'+key+'.json',{parent:'minecraft:item/generated',textures:{layer0:'bugsandbiomes:item/'+key}})
    }
    for(const [slot,drop] of drops.entries()){
      if(!['wing_scales','pigment','shell_fragment','chitin'].includes(drop)){
        item(drop,material(drop))
        lang['item.bugsandbiomes.'+drop]=materials.split(' + ')[slot]
      }
      assert(fs.existsSync(assets+'textures/item/'+drop+'.png'))
    }
    item(id,icon)
    save(assets+'textures/entity/'+id+'.png',atlas)
    save(base+'wildlife/'+id+'.json',JSON.stringify(model)+'\n')
    assert.deepEqual(load(base+'wildlife/'+id+'.json'),model)
    json(data+'advancement/discoveries/'+id+'.json',{criteria:{caught:{trigger:'minecraft:impossible'}}})
  }
  for(const f of [assets+'textures/item/'+id+'.png',assets+'textures/entity/'+id+'.png',assets+'models/item/'+id+'.json',data+'advancement/discoveries/'+id+'.json'])assert(fs.statSync(f).size>0,f)
  json(language,lang)
  profiles[index]=profile
  save(catalogue,'[\n'+profiles.map(p=>'  '+JSON.stringify(p)).join(',\n')+'\n]\n')
  if(original)fs.rmSync(data+'neoforge/biome_modifier/'+id+'.json',{force:true})
  console.log(index+1,id)
}
