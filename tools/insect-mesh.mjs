// The grid repeats every four model units. Trim belongs only to exposed edges.
import {writeFileSync} from 'node:fs'
import {png} from './wildlife/art.mjs'
const root='src/main/resources/assets/bugsandbiomes/'
const id='bugsandbiomes:block/insect_mesh'
function json(path,data) {
  writeFileSync(root+path+'.json',JSON.stringify(data,null,2)+'\n')
}
writeFileSync(root+'textures/block/insect_mesh.png',png(64,(x,y)=>{
  const warp=Math.abs(x%16-7.5)<1, weft=Math.abs(y%16-7.5)<1
  return warp && weft ? 0x99a6a1 : warp ? 0x475657 : weft ? 0x657472 : null
}))
const textures={pane:id,edge:'minecraft:block/polished_andesite',particle:'#pane'}
function model(suffix,elements) {
  json('models/block/insect_mesh'+suffix,{parent:'minecraft:block/block',render_type:'minecraft:cutout',ambientocclusion:false,textures,elements})
}
const parts=[]
function part(suffix,turn=0,when) {
  parts.push({when,apply:{model:id+suffix,y:turn*90}})
}
const edge={texture:'#edge'}
const pane={texture:'#pane'}
// These standalone models use face buckets to group the five pieces of a rail.
// MeshModel draws the visible buckets as unculled geometry, even against dirt.
for (const [suffix,low,high] of [['_bottom',0,.75],['_top',15.25,16]]) {
  function railSection(x,z,x2,z2,side,faces) {
    const material=side?{...edge,cullface:side}:edge
    return {from:[x,low,z],to:[x2,high,z2],
      faces:Object.fromEntries(faces.map(face=>[face,material]))}
  }
  const across=['west','east','up','down']
  const along=['north','south','up','down']
  model(suffix,[
    railSection(6.98,6.98,9.02,9.02,null,['north','south','west','east',suffix==='_bottom'?'up':'down']),
    railSection(6.98,0,9.02,6.98,'north',across),
    railSection(6.98,9.02,9.02,16,'south',across),
    railSection(0,6.98,6.98,9.02,'west',along),
    railSection(9.02,6.98,16,9.02,'east',along)
  ])
}
model('_arm',[{from:[7,0,0],to:[9,16,7],faces:{north:{...edge,cullface:'north'},west:pane,east:pane}}])
model('_center',[{from:[6.98,0,6.98],to:[9.02,16,9.02],faces:{
  up:{...edge,cullface:'up'},down:{...edge,cullface:'down'}
}}])
model('_face',[{from:[7,0,7],to:[9,16,9],faces:{north:pane}}])
model('_end',[{from:[6.96,0,6.96],to:[9.04,16,9.04],faces:{north:edge,east:edge,south:edge,west:edge}}])
part('_center')
const directions=['north','east','south','west']
for (const [turn,side] of directions.entries()) {
  part('_arm',turn,{[side]:'true'})
  part('_face',turn,{[side]:'false'})
}
// Vertical supports at free ends only. Never add a post at an internal join.
part('_end',0,{OR:directions.map(side=>Object.fromEntries(directions.filter(other=>other!==side).map(other=>[other,'false'])))})
json('blockstates/insect_mesh',{multipart:parts})
const all={north:edge,south:edge,west:edge,east:edge,up:edge,down:edge}
function rail(x,y,x2,y2) {return {from:[x,y,7],to:[x2,y2,9],faces:all}}
model('',[rail(0,0,1,16),rail(15,0,16,16),rail(1,0,15,1),rail(1,15,15,16),
  {from:[1,1,7],to:[15,15,9],faces:{north:pane,south:pane}}])
