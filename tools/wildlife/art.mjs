// Item artwork and patterned wing panels use a 24 x 24 grid.
import {buildModel} from './models.mjs'
import {deflateSync} from 'node:zlib'
import {materialPixels} from './materials.mjs'
import assert from 'node:assert/strict'
const crcTable=Array.from({length:256},(_,n)=>{
  for(let bit=0;bit<8;bit++) n=n&1?0xedb88320^(n>>>1):n>>>1
  return n
})
function word(value){const output=Buffer.alloc(4);output.writeUInt32BE(value>>>0);return output}
function chunk(name,data){
  const bytes=Buffer.concat([Buffer.from(name),data])
  let sum=-1
  for(const byte of bytes)sum=crcTable[(sum^byte)&255]^(sum>>>8)
  return Buffer.concat([word(data.length),bytes,word(~sum)])
}
export function png(size,colour){
  const pixels=Buffer.alloc(size*(size*4+1))
  for(let y=0;y<size;y++)for(let x=0;x<size;x++){
    const rgb=colour(x,y)
    if(rgb!=null)pixels.writeUInt32BE((rgb*256+255)>>>0,y*(size*4+1)+1+x*4)
  }
  return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',Buffer.concat([word(size),word(size),Buffer.from([8,6,0,0,0])])),chunk('IDAT',deflateSync(pixels)),chunk('IEND',Buffer.alloc(0))])
}
function shade(c,factor){
  return [16,8,0].reduce((value,shift)=>value*256+Math.min(255,Math.round((c>>shift&255)*factor)),0)
}
export function artwork(profile,design){
  const {id,group,motion}=profile
  const [key,base,accent,detail,pattern]=design.split(' ')
  assert.equal(key,id)
  const palette=[0x25202b,parseInt(base,16),parseInt(accent,16),parseInt(detail,16),0xf9efcd,0x8fc7d3,0x453441,0x372e29]
  assert(palette.every(Number.isFinite))
  palette.push(...palette.map(c=>shade(c,.66)))
  const sprite=Array(576).fill(null)
  const layers=[[],[]]
  let side=1, panel=null
  const pixel=(x,y,c)=>{
    x=side===1?12+x:11-x
    if(x<0||x>=24||y<0||y>=24)return
    sprite[y*24+x]=c
    if(panel)panel[y*24+x]=[side<0?1:2,c]
  }
  function line(x,y,u,v,c){
    const length=Math.max(Math.abs(u-x),Math.abs(v-y),1)
    for(let step=0;step<=length;step++)pixel(Math.round(x+(u-x)*step/length),Math.round(y+(v-y)*step/length),c)
  }
  function oval(x,y,w,h,c){
    for(let i=Math.max(-x,-w);i<=w;i++)for(let j=-h;j<=h;j++){
      const d=(i/(w+.3))**2+(j/(h+.3))**2
      if(d<=1)pixel(x+i,y+j,d>.77||j===h?c+8:c)
    }
  }
  function legs(count,reach,start,end,thick=false){
    for(let i=0;i<count;i++){
      const t=i/(count-1),y=Math.round(start+(end-start)*t)
      const elbow=Math.round(y+(t-.5)*8)
      line(0,y,reach-3,elbow,9)
      if(thick)line(1,y+1,reach-3,elbow+1,1)
      line(reach-3,elbow,reach-1,Math.round(elbow+5*t-2),0)
      pixel(reach-3,elbow,2)
    }
  }
  function antenna(x,y,spread,length){

    line(x,y,x+spread,y-length,0)
    pixel(x+spread,y-length,2)
  }
  const winged=group==='Butterflies'||group==='Moths'
  for(side of [-1,1]){

    if(winged){
      legs(3,4,9,13)
      antenna(0,7,3,5)
      panel=layers[side<0?0:1]
      const narrow=/longwing|hawk_moth|birdwing/.test(id)
      const tails=/swallowtail|luna_moth|moon_moth|comet_moth|ulysses/.test(id)
      for(let x=1;x<12;x++){
        const top=Math.max(2,Math.round(9-x*.84))+(x===11?2:0)
        const bottom=12-Math.floor(x*.24)-(narrow?1:0)
        for(let y=top;y<=bottom;y++){
          let c=y===top||y===bottom||x===11?0:x>8?9:1
          if(pattern==='tiger'&&x%3===0&&y<top+4)c=0
          if(pattern==='band'&&Math.abs(y-x+1)<1.3)c=2
          if(pattern==='stripe'&&(x+y*2)%6<2)c=2
          if(pattern==='glass'&&x<10&&y>top&&y<bottom)continue
          if(pattern==='tip'&&x>7)c=2
          if(pattern==='dust'&&(x*5+y*3)%9<2)c=2
          if(pattern==='spots'&&x%3===1&&y%3===1)c=2
          if(pattern==='lady'&&x>=7)c=y===top+1&&x%2?4:0
          pixel(x,y,c)
        }
        if(x>8)continue
        const low=Math.round(19-(x-4)**2*.32)-(narrow?2:0)
        for(let y=bottom+1;y<=low;y++){
          let c=y===low||x===8?0:y===low-1?3:1
          if(pattern==='glass'&&x<7&&y<low-1)continue
          if(pattern==='stripe'&&y%4===0)c=2
          if(pattern==='dust'&&(x+3*y)%7<2)c=2
          if(pattern==='spots'&&x%3===0&&y%3===1)c=2
          pixel(x,y,c)
        }
      }
      if(tails){line(5,16,6,22,9);line(6,17,7,21,1)}
      if(['eye','ring','egg'].includes(pattern)){
        for(const [x,y] of [[7,7],[4,14]]){
          oval(x,y,2,2,2);oval(x,y,1,1,pattern==='egg'?4:0);pixel(x,y,pattern==='eye'?3:4)
        }
      }else if(pattern!=='glass'){
        pixel(8,5,3);pixel(9,6,3)
        for(const x of [2,4,6])pixel(x,x===4?16:15,pattern==='lady'?3:2)
      }
      panel=null
      line(0,6,0,17,0);line(0,9,0,13,6);pixel(0,7,3)
      if(group==='Moths'){line(1,8,1,13,9);line(0,9,0,12,1)}
    }else if(group==='Spiders'||id==='giant_whip_spider'){
      const big=/birdeater|tarantula|funnel/.test(id)
      legs(4,big?11:10,8,15,big)

      oval(0,15,/orb|garden|wasp|peacock/.test(id)?5:3,4,1)
      if(pattern==='stripe')for(let y=12;y<=18;y+=2)line(0,y,2,y,2)
      else if(pattern==='cross'){line(0,12,0,17,2);line(0,14,3,14,2)}
      else {line(0,13,1,15,2);pixel(2,16,3);pixel(1,17,2)}
      if(id.includes('spiny'))for(const y of [12,15,18])line(4,y,7,y,3)
      oval(0,8,3,3,1);pixel(1,6,4);pixel(2,7,3)
      line(1,5,1,4,0)
      if(id.includes('whip'))antenna(2,7,9,7)
    }else if(group==='Ants'){
      legs(3,8,9,14);antenna(1,5,4,4)
      line(0,6,0,18,0);oval(0,10,2,2,1)
      oval(0,6,2,2,1);pixel(2,6,0)
      oval(0,17,id.includes('honeypot')?5:3,4,2);line(1,15,2,16,3)
      if(id.includes('leafcutter')){oval(2,3,3,2,3)}
    }else if(['Myriapods'].includes(group)||id==='common_woodlouse'||id==='common_glow_worm'){
      const broad=/pill|woodlouse/.test(id)
      legs(broad?7:10,id.includes('house')?10:6,5,19);antenna(0,4,3,3)
      for(let i=0;i<9;i++){
        const w=(broad?5:2)-(i===0||i===8?1:0)
        line(0,4+i*2,w,4+i*2,i===0?2:1);line(0,5+i*2,w,5+i*2,9)
        pixel(w,4+i*2,3)
      }
      if(id==='common_glow_worm')line(0,18,0,21,2)
    }else if(group==='Scorpions'||id==='giant_vinegaroon'){
      legs(4,8,9,14)
      line(1,10,6,7,1);oval(7,6,2,2,1);line(6,5,6,2,2);line(8,5,9,3,9)
      oval(0,12,3,5,1);for(let y=9;y<17;y+=2)line(0,y,2,y,9)
      if(side===1){line(0,16,3,21,2);line(3,21,8,20,2);line(8,20,9,17,1);line(9,17,7,16,3)}
    }else if(group==='Phasmids'||group==='Mantises'||group==='Orthoptera'){
      const mantis=group==='Mantises',hopper=group==='Orthoptera',leaf=/leaf_insect|nymph/.test(id)
      legs(3,9,8,16);antenna(0,5,3,4)
      if(mantis||hopper){

        const y=mantis?9:16
        line(1,y,6,4,1);line(2,y,7,4,2);line(7,4,8,hopper?21:10,9)
        if(mantis)line(8,10,5,7,3)
      }
      line(0,5,0,21,1);oval(0,5,mantis?3:1,1,1);pixel(mantis?3:1,5,0)
      const width=leaf?5:hopper||/goliath|black_beauty|howe|spiny/.test(id)?2:1
      oval(0,15,width,6,1);line(0,11,0,19,2)
      if(leaf)for(const y of [12,15,18])line(1,y,width-1,y-2,2)
      if(mantis||leaf)pixel(1,13,3)
    }else if(['Bees & wasps','Flies','Odonates'].includes(group)||motion==='hover'){
      const dart=group==='Odonates',wasp=/wasp|dauber|hawk|hornet|soldier/.test(id)
      legs(3,id==='giant_cranefly'?11:6,7,12)
      if(group==='Bees & wasps')antenna(1,5,2,3)

      if(dart){
        for(const y of [7,11]){
          line(1,9,10,y,3);line(1,10,10,y+1,3);line(3,y+2,9,y+2,11)
        }
      }else{
        oval(6,10,4,3,3);line(2,11,9,8,11)
        if(group==='Bees & wasps')oval(5,13,3,2,3)
      }
      line(0,5,0,19,0);oval(0,5,2,2,1);pixel(2,5,2)
      oval(0,9,2,2,1)
      if(dart){
        line(0,11,0,22,1);for(let y=12;y<22;y+=3)pixel(0,y,2)
      }else{
        oval(0,16,wasp?2:3,4,1)
        for(let y=14;y<20;y+=2)line(0,y,wasp?1:2,y,2)
        if(wasp)pixel(0,21,0)
      }
    }else if(id==='garden_snail'){
      antenna(1,6,3,5);oval(0,12,2,9,2);oval(0,13,5,5,1)
      oval(0,13,3,3,3);oval(0,13,1,1,1)
    }else{
      const lady=/ladybird|tortoise/.test(id),thin=/weevil|firefly|flour|longhorn|click|earwig|strider/.test(id)
      legs(3,id==='water_strider'?11:8,9,15)
      antenna(1,6,id.includes('longhorn')?9:3,4)
      oval(0,7,2,2,2);pixel(2,6,0)
      if(/weevil|lantern/.test(id))line(0,1,0,7,2)
      if(id==='giraffe_weevil'){line(0,1,0,9,0);line(1,2,2,1,2)}
      if(id==='rainbow_stag_beetle'){line(1,6,3,2,2);line(3,2,2,1,3)}
      if(/stag|atlas|titan/.test(id)){line(1,6,3,2,2);line(3,2,2,1,3)}
      if(id==='atlas_beetle')line(0,1,0,7,0)
      if(id==='common_earwig')line(2,17,1,23,2)
      const width=lady?6:thin?2:4
      oval(0,14,width,6,1);line(0,9,0,19,9)
      line(1,10,Math.min(3,width-1),11,3)
      if(pattern==='spots'){pixel(0,10,0);for(const [x,y] of [[3,12],[1,15],[3,17]])oval(x,y,1,1,2)}
      if(pattern==='stripe')line(2,10,2,18,2)
      if(pattern==='eye'){oval(2,10,2,2,4);oval(2,10,1,1,0)}
      if(id.includes('firefly')){
        line(0,18,1,20,3)
        oval(6,13,3,4,5);line(3,10,8,15,13)
      }
      if(id==='water_strider')line(0,12,0,22,2)
      if(group==='True bugs')line(0,15,width-1,10,2)
    }
  }
  const icon=png(24,(x,y)=>palette[sprite[x+y*24]])
  // Each UV tile holds one material. Keep glass, eyes and wing markings clean.
  if(id==="european_mole_cricket") palette.splice(1,3,0x82573a,0xac7846,0xe4bc8c)
  if(id==="great_green_bush_cricket") palette.splice(1,3,0x73a73f,0x476532,0xb4d868)
  if(id==="periodical_cicada") palette.splice(1,3,0x252228,0x332723,0xe54329)
  if(id==="green_orchid_bee") palette[2]=0x239258
  if(id==="australian_painted_lady") palette[3]=0x5d9ade
  for(let index=0;index<8;index++) palette[index+8]=shade(palette[index],.66)
  const atlas=png(128,(x,y)=>{
    const tile=Math.floor(x/32)+4*Math.floor(y/32)
    const colour=palette[tile]
    if(![1,2,9,10].includes(tile))return colour
    const grain=(x*7+y*11+x*y*5)%17
    return shade(colour,grain<3?.87:grain<6?1.11:1)
  })
  const runs=[]
  for(const grid of layers)for(let y=0;y<24;y++)for(let x=0;x<24;x++){
    const index=y*24+x,cell=grid[index];if(!cell)continue
    const matches=i=>grid[i]?.every((n,k)=>n===cell[k])
    let w=1,h=1
    while(x+w<24&&matches(index+w))w++
    while(y+h<24&&Array.from({length:w},(_,i)=>matches(index+h*24+i)).every(Boolean))h++
    for(let a=0;a<h;a++)grid.fill(null,index+a*24,index+a*24+w)
    runs.push([cell[0],cell[1],x,y,w,h])
  }
  assert(!winged || runs.length>10 && runs.every(r=>r[1]<16&&r[1]>=0))
  return {icon,atlas,model:buildModel(profile,runs)}
}

export function material(id){
  return png(16,materialPixels(id))
}
