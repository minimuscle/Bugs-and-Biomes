"""Build the five original Java 1.21.1 village structure templates, using only stdlib."""
import gzip
from pathlib import Path
from struct import pack

ROOT = Path(__file__).resolve().parents[2] / 'src/main/resources/data/bugsandbiomes/structure/village'

class Byte(int):
    pass

def string(value):
    raw = value.encode('ascii')
    return pack('>H',len(raw))+raw

def kind(value):
    return {Byte:1,int:3,str:8,list:9,dict:10}[type(value)]

def nbt(value):
    if isinstance(value,dict):
        return b''.join(bytes([kind(v)])+string(k)+nbt(v) for k,v in value.items())+b'\0'
    if isinstance(value,list):
        return pack('>Bi',kind(value[0]) if value else 0,len(value))+b''.join(map(nbt,value))
    if isinstance(value,str):
        return string(value)
    return pack('>b' if isinstance(value,Byte) else '>i',value)

def build(style,wood,wall,roof,base,specimen):
    blocks={}
    palette=[]
    def put(x,y,z,name,tag=None,**properties):
        state={'Name':name if ':' in name else 'minecraft:'+name}
        if properties: state['Properties']=properties
        if state not in palette: palette.append(state)
        entry={'pos':[x,y,z],'state':palette.index(state)}
        if tag is not None: entry['nbt']=tag
        blocks[x,y,z]=entry

    def door(x,z,facing):
        for height,half in enumerate(['lower','upper'],2):
            put(x,height,z,wood+'_door',facing=facing,half=half,hinge='left',open='false',powered='false')

    def dome(x,z):
        put(x,3,z,'bugsandbiomes:dome',{'id':'bugsandbiomes:dome','Items':[
            {'Slot':Byte(0),'id':'bugsandbiomes:'+specimen,'count':1}]},facing='north')

    # North faces the road. The floor is one block above the foundation.
    for x in range(1,12):
        for z in range(1,8):
            if x>7 and z<2: continue
            put(x,0,z,base)
            put(x,1,z,base if x in (1,7,11) or z in (1,7) else wood+'_planks' if x<7 else 'grass_block')
            for y in range(2,6):
                put(x,y,z,'air')
            if x<=7:
                if x in (1,7) or z in (1,7):
                    for y in range(2,6):
                        put(x,y,z,wood+'_log' if x in (1,7) and z in (1,7) else wall)
                put(x,5,z,wood+'_planks')
            else:
                edge=x==11 or z in (2,7)
                if edge:
                    for y in range(2,5):
                        put(x,y,z,'waxed_weathered_cut_copper' if x==11 and z in (2,7) else 'glass')
                put(x,5,z,'waxed_weathered_cut_copper' if edge else 'glass')
    for z in range(9):
        for x in range(9):
            if x==8 and 2<=z<=7: continue  # Keep the full-block conservatory roof sealed.
            height=9-abs(x-4)
            if z in (1,7):
                for y in range(6,height): put(x,y,z,wall)
            if x==4: put(x,height,z,roof+'_slab',type='bottom')
            else: put(x,height,z,roof+'_stairs',facing='east' if x<4 else 'west')
            if style=='snowy' and x in (1,7): put(x,height+1,z,'snow',layers='1')
    for x in (2,6):
        for y in (3,4):
            for z in (1,7): put(x,y,z,'glass')
    for z in (3,4,5): put(1,3,z,'glass')
    for z in (3,5,6):
        for y in (3,4): put(7,y,z,'glass')
    door(4,1,'south')
    door(7,4,'east')
    put(4,1,0,'jigsaw',{'id':'minecraft:jigsaw','name':'minecraft:building_entrance',
        'pool':'minecraft:empty','target':'minecraft:empty','joint':'aligned',
        'final_state':'minecraft:'+wood+'_stairs[facing=south]','selection_priority':0,'placement_priority':0},orientation='north_up')
    put(4,0,0,base)
    put(4,5,0,wood+'_planks')
    put(4,4,0,'lantern',hanging='true')
    put(3,4,0,'white_wall_banner',{'id':'minecraft:banner','patterns':[
        {'pattern':'bugsandbiomes:monarch','color':'white'}]},facing='north')
    for x in (2,6):
        put(x,1,0,'dirt')
        put(x,2,0,'poppy' if x==2 else 'oxeye_daisy')
    # Coordinates shared with Cottage.furnish, left half at (4,2,6).
    put(4,2,6,'bugsandbiomes:examination_table',{'id':'bugsandbiomes:examination_table','VillageCottage':style},type='left',facing='north')
    put(3,2,6,'bugsandbiomes:examination_table',type='right',facing='north')
    put(2,2,6,'bookshelf')
    dome(2,6)
    put(5,2,6,'bookshelf')
    put(5,3,6,'bookshelf')
    put(6,2,6,'bugsandbiomes:breeding_terrarium',facing='north')
    put(6,2,2,'chest',{'id':'minecraft:chest','LootTable':'bugsandbiomes:chests/entomologist'},facing='south')
    put(2,2,2,'green_bed',part='head',facing='north')
    put(2,2,3,'green_bed',part='foot',facing='north')
    put(4,4,4,'lantern',hanging='true')
    put(9,1,4,'bugsandbiomes:habitat_core')
    put(9,2,3,'lilac',half='lower')
    put(9,3,3,'lilac',half='upper')
    put(8,2,6,'fern')
    put(10,2,6,'oak_leaves',persistent='true')
    put(9,2,6,'bugsandbiomes:butterfly_feeder' if style in ('plains','savanna','taiga') else 'bugsandbiomes:basking_rock')
    put(10,2,4,'bugsandbiomes:information_plaque')
    result={'DataVersion':3955,'size':[12,10,9],'palette':palette,
            'blocks':sorted(blocks.values(),key=lambda b:('nbt' in b,b['pos'][1])),'entities':[]}
    path=ROOT/style/'entomologist.nbt'
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(gzip.compress(b'\x0a\0\0'+nbt(result),mtime=0))

build('plains','oak','white_terracotta','spruce','cobblestone','ladybug')
build('savanna','acacia','orange_terracotta','acacia','stone_bricks','peacock_spider')
build('desert','jungle','smooth_sandstone','sandstone','cut_sandstone','sacred_scarab')
build('taiga','spruce','spruce_planks','dark_oak','mossy_cobblestone','garden_tiger_moth')
build('snowy','spruce','snow_block','spruce','stone_bricks','northern_grasshopper')
