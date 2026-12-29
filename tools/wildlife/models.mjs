import fs from 'node:fs'
import assert from 'node:assert/strict'

const shapes = new Map(fs.readFileSync(new URL('shapes.txt', import.meta.url),'utf8')
  .trim().split('\n').slice(1).map(line => {
    const [id,...values] = line.split(' ')
    return [id,values.map(Number)]
  }))

// Coordinates are model pixels, height above ground, +Z towards the tail.
// Map each part to a pivot and local cuboids. Only patterned wing panels
// share pixel art with the item. All other surfaces have their own geometry.
export function buildModel({id,group,motion}, wingPanels) {
  const [width,length,depth,reach] = shapes.get(id)
  const is = expression => expression.test(id)
  const model = {}
  let part
  function joint(name,x,y,z) {
    part = model[name] = {pivot:[x,y,z], boxes:[]}
  }
  joint('body',0,0,0)
  function box(colour,x,y,z,w,h,d,pitch=0,yaw=0) {
    const [a,b,c] = part.pivot
    const values = [colour,x-a,b-y,z-c,w,h,d,pitch,yaw]
    assert(values.every(Number.isFinite) && Math.min(w,h,d)>0 && Math.max(w,h)+d<16, id)
    part.boxes.push(values.map(value=>Math.round(value*10000)/10000))
  }
  function rod(colour,start,end,thickness) {
    const [x,y,z] = start
    const [dx,dy,dz] = end.map((v,i)=>v-start[i])
    box(colour,x+dx/2,y+dy/2,z+dz/2,thickness,thickness,Math.hypot(dx,dy,dz)+thickness*.42,
      Math.atan2(dy,Math.hypot(dx,dz)),Math.atan2(dx,dz))
  }
  function sides(draw) {
    for(const side of [-1,1]) {
      const save = part
      draw(side)
      part = save
    }
  }
  // Stepped, inset upper and lower surfaces keep the flanks visible.
  function dome(colour,y,z,w,h,d,cap=colour) {
    box(colour,0,y,z,w,h*.64,d*.82)
    box(colour,0,y,z,w*.75,h*.59,d)
    box(cap,0,y+h*.37,z,w*.76,h*.26,d*.7)
    box(colour+8,0,y-h*.37,z,w*.72,h*.26,d*.69)
  }
  function head(y,z,w,h,d,colour,eye=.72,antenna=2,eyeColour=8) {
    joint('head',0,y,z+d*.38)
    box(colour,0,y,z,w,h,d)
    box(colour,0,y+h*.47,z,w*.72,h*.22,d*.78)
    sides(s=>{
      const x=s*w*.398, front=z-d*.46
      box(eyeColour,x,y+h*.08,front,eye,eye,eye*.72)
      box(4,x-eye*.12,y+h*.08+eye*.19,front-eye*.35,eye*.29,eye*.27,eye*.12)
      if(!antenna)return
      const mid=[s*(w*.26+antenna*.19),y+h*.38+antenna*.28,front-antenna*.48]
      const tip=[s*(w*.26+antenna*(group==='Ants'?.35:.55)),mid[1]+.12,front-antenna]
      rod(0,[s*w*.25,y+h*.31,front+.12],mid,.2)
      rod(0,mid,tip,.16)
      box(2,...tip,.32,.28,.38)
      if(is(/longhorn/))for(const end of [mid,tip])box(1,...end,.43,.4,.52)
      if(group==='Moths'||is(/cockchafer|fire_coloured/))for(let i=0;i<4;i++){
        const [a,b,c]=mid.map((v,k)=>v+(tip[k]-v)*i/4)
        rod(1,[a,b,c],[a+s*(.55-i*.09),b+.12,c+.13],.14)
      }
    })
    part=model.body
  }
  // Each leg turns about its socket, carrying its bent knee, shin and toe.
  function legs(count,half,y,front,back,span,gauge=.4,rise=.8,fan=3) {
    sides(s=>{
      for(let i=0;i<count;i++){
        const t=2*i/(count-1)-1, z=front+(back-front)*i/(count-1)
        const root=[s*half,y,z]
        const long = is(/house_centipede|water_strider|cranefly|huntsman/)
        const knee=[s*(half+(span-half)*.55),y+rise+(1-Math.abs(t))*.32,z+t*fan*.62]
        const foot=[s*span*(1-.13*Math.abs(t)),gauge*.36,z+t*fan]
        if(long)foot[2]+=t*1.8
        joint('leg'+s+'_'+i,...root)
        const limb=is(/emerald_cockroach/)?2:is(/amazonian|redheaded_centipede/)?3:is(/ladybird|cockchafer/)?2:1
        rod(limb,root,knee,gauge)
        if(is(/sacred_scarab/)&&i===0)for(let j=0;j<3;j++)
          box(1,knee[0]+s*j*.44,knee[1]-j*.56,knee[2]-.44,.81,.61,1.11)
        rod(limb===1?9:limb,knee,foot,gauge*.72)
        box(2,...knee,gauge*1.22,gauge*1.15,gauge*1.25)
        rod(0,foot,[foot[0]+s*.48,foot[1],foot[2]+t*.48],gauge*.6)
        if(is(/house_centipede|hairy_scorpion/))box(3,...foot,.56,.32,.62)
        if(is(/orchid_mantis|flower_mantis|leaf_insect|ghost_mantis|violin_mantis/)||
           (i===count-1 && is(/diving_beetle|whirligig|green_orchid_bee/)))
          box(2,...knee,gauge*3.4,gauge*1.75,gauge*3.9)
        if(is(/spiny_|nymph/))rod(3,knee,[knee[0]+s*.45,knee[1]+.65,knee[2]],.24)
      }
    })
  }
  // A tiny overlap survives rounding through the model bake. Offset every
  // other segment slightly to avoid coplanar faces along the banding.
  function abdomen(y,z,count,paint,taper=.35) {
    const step=length/count
    for(let i=0;i<count;i++){
      const factor=1-taper*Math.pow((i+.5)*2/count-1,2)
      const at=z+step*(i+.5)
      box(paint(i),0,y,at,width*factor-i%2*.012,depth*factor*.78-i%2*.012,step+.008)
      box(paint(i),0,y+depth*factor*.38,at,width*factor*.7,depth*factor*.24,step*.94)
    }
  }
  function jaws(y,z,span,size) {
    sides(s=>{
      const corner=[s*span*1.35,y+.18,z-size*.64]
      rod(0,[s*span,y,z],corner,size*.23)
      rod(0,corner,[s*span*.42,y+.48,z-size],size*.18)
      if(size>2)rod(0,corner,[s*span*.43,y+.12,z-size*.55],.38)
    })
  }
  function wings(y,dragon=false) {
    sides(s=>{
      joint('wing'+s,s*.55,y,-1.4)
      const tint=is(/tarantula_hawk|violet_carpenter|beautiful_demoiselle/)?3:5
      for(let i=0;i<(dragon?2:1);i++){
        const sweep=dragon?(i?.32:-.14):.69
        const z=-1.4+i*1.25
        const point=t=>[s*(.55+t*reach),y+i*.15,z+t*reach*sweep]
        rod(0,point(0),point(.94),.18)
        const angle=-s*Math.atan(sweep)
        const chord=dragon?1.4:2.2
        for(let k=0;k<3;k++){
          const [a,b,c]=point([.16,.57,.9][k])
          const colour=is(/broad_bodied/)&&k===0?2:(is(/banded_demoiselle/)&&k===1)||(is(/saddlebags/)&&i&&k===0)?2:tint
          box(colour,a,b,c+chord*.42,reach*[.34,.51,.18][k]*Math.hypot(1,sweep),.125,
            chord*[.78,1,.67][k],0,angle)
        }
        box(0,...point(.88),.58,.21,.31,0,angle)
      }
    })
  }
  if(group==='Butterflies'||group==='Moths'){
    const moth=group==='Moths', bulk=moth?2.42:1.8
    dome(moth?1:0,2.27,-1,bulk,bulk,3.55,moth?2:1)
    abdomen(2.15,.35,5,i=>is(/hawk_moth|cecropia/)&&i%2?2:moth?1:0,.5)
    head(2.38,-3.18,bulk*.81,1.5,1.44,0,.64,moth?2.2:3)
    legs(3,bulk*.36,1.92,-2.12,.06,2.83,.245,.13,1.8)
    if(is(/hummingbird/))rod(0,[0,2.1,-3.7],[0,1.1,-7.3],.18)
    if(is(/deaths_head/)){
      box(2,0,3.48,-1,1.22,.15,1.02)
      sides(s=>box(0,s*.28,3.56,-1,.25,.08,.27))
    }
    sides(s=>{
      joint('wing'+s,s*.69,2.62,-1)
      const scale=(reach-.69)/11
      const chord=is(/longwing|hawk_moth/)?.53:moth?.68:.61
      for(const [index,colour,x,z,w,d] of wingPanels)if(index===(s<0?1:2)){
        box(colour,s*.69+(x+w/2-12-s)*scale,2.62,(z+d/2-12)*chord,w*scale,.21,d*chord)
      }
      if(is(/australian_painted/))for(let i=0;i<3;i++){
        const x=s*(.69+(2.5+i*1.7)*scale)
        box(0,x,2.62,2.21,.89,.26,.85)
        box(3,x,2.62,2.21,.41,.3,.4)
      }
      if(is(/comet_moth/))rod(2,[s*(.69+5.5*scale),2.62,6.2],[s*6,2.62,10],.39)
      if(is(/brimstone|atlas_moth|birdwing/))rod(1,[s*(reach-.7),2.62,-4],[s*(reach+.6),2.62,-6],.55)
    })
  } else if(group==='Beetles'){
    const y=1.35+depth*.43
    const neck=is(/giraffe/), fire=is(/firefly/), grub=is(/glow_worm/)
    const thorax=width*(neck?.45:.86)
    dome(grub?1:2,y,-1.55,thorax,depth*.88,3.25)
    if(grub)abdomen(y,-.25,8,i=>i>5?2:1)
    else {
      box(9,0,y-.42,length*.41,width*.85,depth*.51,length)
      sides(s=>{
        const half=width*.5
        if(motion==='beetle'&&!is(/ironclad|death_feigning/)) {
          joint('flight'+s,s*half*.46,y+.01,.05)
          box(5,s*half*.72,y+.01,length*.65,half*.82,.13,length*1.42)
          box(13,s*half*.33,y+.02,length*.65,.19,.17,length*1.42)
          joint('shell'+s,s*half*.54,y,-.14)
        }
        const shell=(c,level,w,h,d)=>box(c,s*(w*.5+.035),y+level*depth,length*.43,w,h*depth,d*length)
        shell(9,-.09,half,.45,.91)
        shell(1,.16,half*.97,.39,.89)
        shell(1,.13,half*.68,.36,1)
        if(is(/ladybird/))box(0,s*.245,y+depth*.48,length*.09,.49,.22,.86)
        if(is(/tortoise/))shell(4,.05,half*1.12,.12,.96)
        if(is(/goliath/))box(2,s*half*.28,y+depth*.56,length*.39,.63,.12,length*.51)
        if(is(/rainbow/))box(2,s*half*.91,y+depth*.36,length*.44,.45,.18,length*.7)
        shell(1,.385,half*.78,.19,.83)
        shell(1,.51,half*.52,.09,.6)
        if(is(/ladybird|tiger_beetle|longhorn|japanese|cockchafer|ironclad|death_feigning/)){
          for(let i=0;i<3;i++){
            const sideSpot=i===1||is(/japanese|cockchafer/)
            box(is(/ladybird|longhorn/)?0:3,s*half*(sideSpot?.937:.32),y+depth*(sideSpot?.19:.556),
              length*(.19+i*.24),sideSpot?.42:.8,sideSpot?.77:.13,.83)
          }
        }
        if(is(/jewel|rainbow|goliath|chafer|violet_ground|ironclad|diving|tortoise/))
          box(is(/goliath|violet_ground|diving/)?2:3,s*half*.67,y+depth*.48,length*.43,.38,.16,length*.68)
        part=model.body
        if(is(/ladybird|goliath/))box(is(/ladybird/)?4:1,s*thorax*.29,y+depth*.44,-1.64,.74,.24,1.74)
        if(is(/eyed_click/)){
          box(3,s*.88,y+depth*.435,-1.55,.91,.16,1.34)
          box(0,s*.88,y+depth*.48,-1.55,.59,.14,1)
        }
      })
    }

    if(fire){box(3,0,y-.25,length*.95,2.52,1.56,1.44);wings(y+.77)}
    if(neck)rod(2,[0,y,-2.3],[0,y+2.6,-5.6],1.12)
    const hy=y+(neck?2.6:0), hz=neck?-6:-3.72
    head(hy,hz,Math.max(1.6,thorax*.78),depth*.62,1.95,grub?1:2,.89,is(/longhorn|titan/)?5.6:1.6)
    if(is(/acorn/))rod(2,[0,y,-4.35],[0,y-1.52,-7.9],.55)
    if(is(/stag|titan|tiger_beetle|scarab|goliath/))jaws(y,-4.35,1.14,is(/stag/)?3.9:1.8)
    if(is(/atlas_beetle/)){
      rod(0,[0,y,-4.5],[0,y+.6,-7],.84)
      rod(0,[0,y+.6,-7],[0,y+1.72,-8.22],.58)
      sides(s=>rod(2,[s*1.4,y+.85,-2],[s*1.25,y+2.85,-6.7],.68))
    }
    legs(3,thorax*.32,y-.4,-2.22,1.67,reach,width*.117,.63,2.7)
  } else if(group==='Spiders'||is(/giant_whip_spider/)){
    const jump=is(/jumping|peacock/), heavy=is(/tarantula|birdeater|funnel_web/)
    const y=jump?2.55:2.16, back=y+depth*.14
    dome(1,back,length*.44,width,depth,length)
    const w=jump?4.2:heavy?4:3.2
    dome(1,y,-1.75,w,jump?3:2.3,4.2)
    legs(is(/whip_spider/)?3:4,w*.34,y,-3.05,-.22,reach,heavy?.87:jump?.61:.39,jump?.62:heavy?1.52:1.12,4)
    sides(s=>{
      const size=jump?1.28:.67
      box(8,s*size*.61,y+.24,-3.91,size,size,size*.72)
      box(4,s*size*.61-.14,y+.24+size*.2,-3.91-size*.37,size*.29,size*.25,.12)
      box(8,s*(w*.39),y+.25,-3.55,size*.52,size*.52,.56)
      rod(jump?3:9,[s*.64,y-.34,-3.52],[s*.85,y-.98,-4.52],jump?.66:.44)
      if(is(/spiny_orb/))for(let k=-1;k<=1;k++)
        rod(2,[s*2.5,back,1.6+k],[s*4.3,back+.93,1.6+k*2.2],.49)
      if(s===1&&is(/whip_spider/))jaws(y,-3.47,1.31,2.7)
      if(is(/whip_spider/))rod(0,[s*1.3,y,-3],[s*7,y+1,-8],.18)
      if(is(/wandering|raft|golden_silk|funnel_web|jewel/))
        box(2,s*width*.33,back+depth*.49,length*.44,.34,.16,length*.57)
    })
    const top=back+depth*.5
    if(is(/garden|redback/)){
      box(2,0,top,length*.44,.75,.17,length*.64)
      if(!is(/redback/))box(2,0,top+.02,length*.34,2.45,.16,.52)
    }
    if(is(/wasp|zebra/))for(let i=0;i<3;i++)box(2,0,top,length*(.21+i*.23),width*.74,.18,.54)
    if(is(/tarantula|birdeater/))sides(s=>{
      for(let i=0;i<3;i++)box(is(/jewel/)?3:2,s*(.51+i*.31),top-.06,length*(.27+i*.16),.41,.24,.65)
    })
    if(is(/bold/))box(2,0,top,1.75,1,.18,.88)
    if(is(/peacock/)){
      joint('fan',0,back,2)
      box(1,0,back+1.85,2,5,3.85,.71)
      for(let i=-2;i<=2;i++)box(i%2?2:3,i*.89,back+2.8-Math.abs(i)*.36,1.63,.55,1.62,.19)
    }
  } else if(group==='Ants'){
    const y=is(/silver/)?3.1:2.42
    dome(1,y,-1.33,2.15,2,3.65)
    rod(9,[0,y,0],[0,y+.2,2],.86)
    box(1,0,y+.32,.88,1.25,1.42,.84)
    const colour=is(/wood|weaver|fire_ant|bull|head_ant|honeypot/)?2:1
    const back=Math.max(y+.17,depth*.52)
    dome(colour,back,1.44+length*.5,width,depth,length)
    if(is(/honeypot|banded|silver/))for(let k=0;k<2;k++)
      box(is(/honeypot/)?3:2,0,back,1.44+length*(.36+.3*k),width+.08,depth*.75,.43)
    head(y,-4,3.03,2.48,2.45,1,.83,2.9)
    jaws(y-.35,-4.99,.81,is(/bull|bullet/)?2.52:1.23)
    if(is(/leafcutter/)){
      rod(3,[0,y-.18,-5.7],[1.6,y+4,-5.76],.38)
      for(let i=0;i<4;i++)box(3,i*.64,y+1.1+i,-5.77,i===3?1.8:3.56,1.11,.36)
    }
    legs(3,.71,y-.33,-2.54,-.13,reach,.36,.77,3.2)
  } else if(group==='Phasmids'||group==='Mantises'){
    const mantis=group==='Mantises', leaf=is(/leaf_insect/), curl=is(/spiny_leaf/)
    const y=mantis?3:2.72, stem=mantis?1.63:Math.min(1.68,width)
    box(1,0,y,-1.9,stem,stem,4.4)
    if(curl){
      let base=[0,y,0]
      for(let i=0;i<6;i++){
        const tip=[0,y+[0,.2,.9,2,3,3.5][i],[1,2,3,3.4,3.1,2.2][i]]
        rod(i%2?1:2,base,tip,1.64)
        sides(s=>rod(3,[s*.5,tip[1],tip[2]],[s*1.41,tip[1]+.39,tip[2]+.16],.31))
        base=tip
      }
    } else {
      abdomen(y,-.2,7,i=>i===6||is(/stick/)&&i%3===0?2:1,leaf?.74:.36)
      if(leaf||mantis)rod(2,[0,y+depth*.39,0],[0,y+depth*.39,length*.81],.25)
      if(leaf)for(let i=1;i<=3;i++)sides(s=>{
        const z=length*i*.18
        rod(2,[0,y+depth*.46,z],[s*width*.36,y+depth*.37,z+.86],.16)
      })
      if(is(/black_beauty|goliath_stick|bornean|chinese_mantis|spiny_flower/))sides(s=>{
        box(is(/goliath/)?3:2,s*width*.38,y+depth*.29,1.37,width*.39,.35,3.35)
        if(is(/spiny_flower/)){
          box(0,s*.87,y+depth*.5,1.49,.77,.29,.89)
          box(3,s*.87,y+depth*.58,1.49,.37,.16,.43)
        }
      })
      if(is(/spiny|nymph|thistle/))for(let i=0;i<5;i++)sides(s=>
        rod(2,[0,y,length*i*.18],[s*width*.59,y+1.38,length*i*.18+.37],.34))
    }
    const crest=is(/ghost|violin|thistle|dead_leaf/)
    const hy=mantis?y+(crest?4.55:3.42):y+.24, hz=mantis?-4.65:-4.78
    if(mantis){
      rod(1,[0,y,-2.9],[0,hy,hz],crest?.88:1.22)
      if(crest||is(/devils/))box(2,0,y+1.45,-3.6,3.36,1.83,.86)
      sides(s=>{
        joint('arm'+s,s*.44,hy-.87,-4.31)
        const elbow=[s*1.88,y+.34,-5], wrist=[s*1.98,hy-.63,-6.76]
        rod(1,part.pivot,elbow,.55)
        rod(is(/devils/)?3:1,elbow,wrist,is(/giant_asian|devils/)?1.12:.82)
        rod(2,wrist,[s*1.9,y+.33,-6.34],.41)
        for(let i=0;i<3;i++)box(3,s*1.9,y+.8+i*.61,-5.73-i*.43,.3,.21,.72)
      })
    }
    head(hy,hz,mantis?2.88:1.52,mantis?1.77:1.32,1.72,1,mantis?.98:.57,crest?2.32:1.9)
    if(crest)rod(1,[0,hy+.6,hz],[0,hy+2.35,hz+.58],.68)
    legs(mantis?2:3,stem*.32,y,-3.2,-.26,reach,mantis?.51:.36,1.26,mantis?2.8:4.3)
  } else if(['Bees & wasps','Flies','Odonates'].includes(group)){
    const dragon=group==='Odonates', fly=group==='Flies', wasp=is(/wasp|hornet|dauber|hawk/), thin=is(/crane|damselfly|demoiselle/)
    const y=thin?2.32:3
    const chest=thin?1.7:dragon?2.62:wasp?3.1:3.68
    dome(is(/bumblebee|emperor|teddy/)?2:1,y,-1.28,chest,chest*.92,3.7)
    if(is(/bumblebee|teddy|bee_fly/))sides(s=>{
      box(2,s*1.43,y+.79,-1.62,1,1.41,2.39)
      box(1,s*1.11,y+1.31,-1.55,.87,1.06,1.67)
    })
    if(wasp)rod(9,[0,y,-.15],[0,y,2],.85)
    const start=wasp?1.36:.18
    abdomen(y,start,dragon?9:6,i=>{
      if(is(/blue_tailed/))return i===7?2:1
      if(is(/banded_bee|hoverfly|hornet|common_wasp|petaltail/))return i%2?2:1
      if(is(/bumblebee/))return i>3?4:i===2?2:1
      return i===5&&!dragon?9:1
    },wasp?.79:dragon?.24:.53)
    if(wasp)rod(0,[0,y,start+length-.25],[0,y-.34,start+length+.88],.32)
    head(y,-3.75,thin?2:3.17,thin?1.4:2.43,2.06,is(/giant_hornet/)?1:9,
      thin?.92:fly||dragon?1.67:1,fly||dragon?0:1.87,is(/bottle/)?2:dragon?2:8)
    if(is(/bee_fly/))rod(0,[0,y,-4.68],[0,y-1,-7.5],.31)
    legs(3,chest*.31,y-.52,-2.55,-.2,is(/crane/)?6.8:3.5,thin?.23:.36,.1,dragon?1.33:2.4)
    wings(y+chest*.34,dragon)
  } else if(group==='Scorpions'||is(/vinegaroon/)){
    const y=1.92, claw=is(/emperor|forest|flat_rock/)?2.1:1.28
    dome(1,y,-1.73,width,depth,4.1)
    abdomen(y,-.28,6,i=>i%2?1:9)
    legs(4,width*.35,y,-2.55,1.9,reach,.48,.81,2.6)
    sides(s=>{
      box(8,s*.53,y+depth*.49,-2.68,.43,.39,.5)
      joint('arm'+s,s*width*.32,y,-2.56)
      const hinge=[s*reach*.72,y+.3,-3.96]
      rod(1,part.pivot,hinge,.82)
      rod(2,hinge,[s*reach*.65,y+.64,-5.56],.96)
      box(1,s*reach*.65,y+.71,-5.74,claw,claw*.88,2.34)
      for(const direction of [-1,1])rod(1,[s*reach*.65+direction*claw*.37,y+.7,-6.5],
        [s*reach*.63+direction*.25,y+.89,-8.22],claw*.32)
    })
    joint('tail',0,y,length-.75)
    const radius=width*.3
    let base=part.pivot
    if(is(/vinegaroon/))rod(2,base,[0,y+2.8,length+4],.2)
    else {
      for(const [rise,offset] of [[.64,.49],[2,1],[3.45,.57],[4.54,-.67],[4.74,-2.32]]){
        const end=[0,y+rise*depth*.42,length+offset]
        rod(2,base,end,radius)
        base=end
      }
      box(1,...base,radius*1.22,radius*1.28,1.51)
      rod(0,base,[0,base[1]-1.25,base[2]-1.05],.46)
    }
  } else if(group==='Myriapods'||is(/woodlouse/)){
    const pill=is(/pill|woodlouse/), centipede=is(/centipede/)
    const y=.62+depth*.5, count=pill?7:is(/giant_centipede|redheaded_centipede/)?21:centipede?15:16
    abdomen(y,-length/2,count,i=>i%2?1:9,.22)
    head(y,-length/2-.54,width*.81,depth*.71,1.46,centipede?2:1,.41,centipede?2.9:1.23)
    legs(count,width*.28,y-.19,-length*.46,length*.46,reach,pill?.34:.23,.13,centipede?2.45:.62)
    if(is(/dragon_millipede|greenhouse/))for(let i=0;i<count;i++)sides(s=>{
      const z=length*((i+.5)/count-.5)
      rod(2,[s*width*.25,y+.24,z],[s*width*.7,y+.69,z+.18],.26)
    })
    if(centipede)sides(s=>rod(2,[s*.46,y,length*.46],[s*2.41,y+.56,length*.5+2.4],.26))
  } else if(is(/garden_snail/)){
    box(2,0,.79,0,3.25,1.42,10)
    box(3,0,.39,0,3.68,.55,9)
    dome(1,3.86,1,width,depth,length,9)
    sides(s=>{
      for(let i=0;i<3;i++)box(i%2?9:2,s*(2.51+i*.11),3.89,1,.27,3.23-i,3.9-i*1.25)
      rod(2,[s*.87,1.86,-4.45],[s*1.47,4.5,-5.44],.35)
      box(0,s*1.47,4.5,-5.44,.73,.72,.7)
      box(4,s*1.47,4.65,-5.8,.25,.25,.11)
    })
    box(2,0,1.61,-4.02,2.92,2.17,2.39)
  } else {
    assert(['True bugs','Orthoptera','Other'].includes(group),id)
    const hopper=group==='Orthoptera', mole=is(/mole_cricket/), y=hopper?2.85:2.13
    const chest=Math.min(width+1,3.66)
    dome(1,y,-1.82,chest,depth,4)
    abdomen(y,-.4,6,i=>is(/rainbow|lubber|weta/)&&i%2?2:1,is(/shield|cicada/ )?.72:.37)
    head(y+.19,-4.15,chest*.84,depth*.93,2,is(/cicada/)?0:1,hopper?1:.81,is(/bush_cricket/)?6.5:is(/cricket|weta/)?4.6:1.96,is(/cicada/)?3:8)
    legs(hopper&&!mole?2:3,chest*.27,y-.3,-2.96,hopper&&!mole?-1.4:.21,reach*.86,.39,.65,2.62)
    sides(s=>{
      if(hopper&&!mole){
        joint('leg'+s+'_2',s*chest*.33,y,-.29)
        const knee=[s*reach*.67,y+2.62,length*.64], foot=[s*reach,.25,1.34]
        rod(1,part.pivot,knee,1.18)
        rod(2,knee,foot,.51)
        rod(0,foot,[s*reach,.23,-.27],.34)
        for(let i=0;i<3;i++)rod(3,knee.map((v,k)=>v+(foot[k]-v)*(.22+i*.19)),
          [s*reach*.91,y+1.72-i,length*.74-i*.45],.21)
      }
      if(mole||is(/giant_water/))box(2,s*2.14,y-1.12,-4.12,1.43,1.46,2.13)
      if(hopper&&!mole)box(2,s*width*.38,y+depth*.32,1.36,.49,.38,4.34,.08,s*.09)
      if(is(/earwig/)){
        rod(2,[s*.66,y,5.33],[s*1.44,y,7.15],.55)
        rod(2,[s*1.44,y,7.15],[s*.35,y+.48,8.48],.42)
      }
      if(is(/firebug|shieldbug|froghopper/))box(2,s*.85,y+depth*.49,1.74,1.12,.27,1.38)
      if(is(/cicada|lantern/)){
        joint("wing"+s,s*.81,y+depth*.35,-2.15)
        part.sweep=s*.94
        if(is(/lantern/))for(let i=0;i<3;i++)box(3,s*(1.14+i*.23),y+depth*.38+.33-i*.16,i*1.42,.58,.26,.65)
        box(5,s*1.36,y+depth*.38,1.2,2.32,.29,8,.11,s*.16)
        rod(9,[s*.53,y+depth*.38+.52,-2.6],[s*2.04,y+depth*.38-.32,5],.19)
      }
      if(is(/armoured/))for(let i=0;i<3;i++)rod(2,[s*1.4,y+.7,-i],[s*2.4,y+1.91,-i],.42)
    })
    if(is(/lantern/))rod(2,[0,y,-4.72],[0,y+2.6,-7],.73)
    if(is(/wheel_bug/))for(let i=-2;i<=2;i++)box(2,0,y+1.24,-1.72+i*.47,.47,2.7-Math.abs(i)*.68,.38)
  }
  return model
}
