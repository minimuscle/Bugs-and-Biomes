// Original profession overlays in VillagerModel UV space, two samples per model unit.
import {png} from '../wildlife/art.mjs'
import {mkdirSync,writeFileSync} from 'node:fs'
import {dirname} from 'node:path'
const root='src/main/resources/assets/bugsandbiomes/textures/entity/'
function write(path,data){
  mkdirSync(dirname(root+path),{recursive:true})
  writeFileSync(root+path,data)
}
let pixels=new Map()
function rect(x,y,width,height,colour) {
  for(let row=y*2;row<(y+height)*2;row++)
    for(let column=x*2;column<(x+width)*2;column++) pixels.set(row*128+column,colour)
}
const cloth=0xeed9aa, cream=0xffedc4, shadow=0xb9996b, straw=0xd2a356, light=0xf3cd78,
  green=0x455531, leaf=0x62723e, pine=0x283521, leather=0x844721, edge=0x472619, gold=0xffc950
function sprite(x,y,rows,palette){
  rows.forEach((row,j)=>[...row].forEach((letter,i)=>{
    if(letter!=='.')rect(x+i/2,y+j/2,.5,.5,palette[letter])
  }))
}
// Field hat crown, hatband, broad square brim and brass hand lens.
rect(40,0,16,8,straw)
rect(32,8,32,4,straw)
rect(32,8,32,.5,light)
rect(32,10,32,2,pine)
rect(32,10,32,.5,green)
rect(30,47,34,17,straw)
for (const x of [31,47]){
  for(let border=0;border<3;border++){
    const colour=[0x966333,light,0xbb853f][border]
    rect(x+border,48+border,16-2*border,16-2*border,colour)
    rect(x+border+.5,48+border+.5,15-2*border,15-2*border,straw)
  }
}
sprite(44,8.5,['..ggg..','.gwwbb.','gwcaabg','gwcaabg','gbbaagg','.ggggg.','..ddd..'],
  {g:gold,b:0x53768a,c:0xa6dbdb,w:0xfffee5,a:0x83bbcc,d:edge})
// Cream sleeves and leather cuffs. Keep the central folded hands visible.
rect(48,22,8,4,cream)
rect(44,26,16,8,cloth)
rect(44,26,16,1,cream)
rect(44,31,16,1,shadow)
rect(44,32,16,2,leather)
rect(44,33.5,16,.5,edge)
for (const x of [44,50,56,62])rect(x,42,2,4,leather)
// Long robe, buttoned vest, two patch pockets and cross-body satchel.
rect(0,44,28,20,0x613b2b)
rect(0,63,28,1,edge)
rect(0,44,28,13,green)
rect(0,56,28,1,pine)
rect(6,44,8,12,leaf)
rect(9.5,44,1,12,green)
for(let row=0;row<4;row++)rect(8+row*.5,44+row*.5,4-row,.5,cream)
for(let row=0;row<4;row++)rect(10,47+row*2,.5,.5,gold)
for (const x of [6.5,11]){
  rect(x,51.5,2.5,3.5,pine)
  rect(x,52,2.5,2.5,green)
  rect(x,51.5,2.5,.5,0x849052)
  rect(x+1,52,.5,.5,straw)
}
for(let i=0;i<19;i++){
  for(const x of [6+i*.5,26-i*.5]){
    rect(x,44+i*.5,1.5,.5,edge)
    rect(x+.5,44+i*.5,1,.5,leather)
  }
}
rect(13,52,6,5.5,edge)
rect(13.5,52.5,5,4.5,leather)
rect(13,54.5,6,.5,edge)
rect(13,52,6,2.5,0xad6131)
rect(15.5,54,1,1,gold)
rect(0,34,16,4,edge)
rect(0,34,16,.5,leather)
function overlay() {
  return png(128,(x,y)=>pixels.get(y*128+x))
}
for(const entity of ['villager','zombie_villager']){
  const path=entity+'/profession/entomologist.png'
  write(path,overlay())
  write(path+'.mcmeta','{"villager":{"hat":"full"}}\n')
}
const metals=[0xada697,0xe5f4f6,gold,0x37ed83,0x50f2ed]
metals.forEach((metal,index)=>{
  pixels=new Map()
  sprite(10.5,44.5,['m.....m','hm.d.mh','mmmdmmm','.mmdmm.','.md.dm.'],{m:metal,d:edge,h:0xfff6cd})
  write('entomologist/pin_'+(index+1)+'.png',overlay())
})
const wing=['##........','#w##......','##oo##...#','#wooao#..#','.#oooao##.','.#aoooao##','..#aoooao#','..##aaaoo#','...####aa#','..#waaoo##','.#waoooao#','.#aoooao#.','..#oaa##..','...###....']
const colours={'#':0x281e22,w:0xffebbe,a:0xbe4a14,o:0xff9428}
write('banner/monarch.png',png(64,(x,y)=>{
  if(x<1 || x>41 || x===21)return null
  const column=(x-1)%21
  return colours[wing[y-14]?.[Math.min(column,19-column)]]
}))
