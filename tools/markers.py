"""Rebuild wind marker block, inventory and data JSON for Minecraft 1.21.1."""
import json
from pathlib import Path
root=Path('src/runtime/resources')
assets=root/'assets/principia_weather'
data=root/'data/principia_weather'
def write(p,v):
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps(v,ensure_ascii=False,indent=2)+'\n')
def box(a,b,t):
    return {'from':a,'to':b,'faces':{f:{'texture':'#'+t} for f in 'up down north south east west'.split()}}
textures={k:'minecraft:block/'+v for k,v in dict(particle='oak_planks',wood='oak_planks',dark='dark_oak_planks',r='red_wool',w='white_wool',y='yellow_wool').items()}
post=[box([5,0,5],[11,1,11],'dark'),box([7.25,1,7.25],[8.75,11,8.75],'wood')]
write(assets/'models/block/marker_post.json',dict(textures=textures,elements=post))
defs={
'pinwheel':('小型風車','Pinwheel',['stick','paper','string'],[([8,11,6],[10,16,7],'r'),([6,6,6],[8,11,7],'r'),([3,11,6],[8,13,7],'w'),([8,9,6],[13,11,7],'w'),([7,10,5],[9,12,8],'wood')]),
'weather_vane':('風見鶏','Weather Vane',['stick','feather','oak_planks'],[([2,10,7],[14,11,9],'dark'),([5,11,7],[10,14,9],'dark'),([4,13,7],[6,15,9],'dark'),([4,15,7],[6,16,9],'r'),([2,13,7],[4,14,9],'y'),([10,13,7],[12,15,9],'dark')]),
'windsock':('吹き流し','Windsock',['stick','string','red_wool','white_wool'],[([8+i*1.5,9+i*.2,6+i*.2],[9.5+i*1.5,13-i*.2,10-i*.2],'wr'[(i+1)%2]) for i in range(5)])}
for name,(ja,en,ingredients,parts) in defs.items():
    id='principia_weather:'+name
    write(assets/f'blockstates/{name}.json',{'variants':{'':{'model':'principia_weather:block/marker_post'}}})
    write(assets/f'models/item/{name}.json',dict(parent='minecraft:block/block',textures=textures,elements=post+[box(*p) for p in parts]))
    write(data/f'recipe/{name}.json',dict(type='minecraft:crafting_shapeless',category='misc',
        ingredients=[{'tag':'minecraft:planks'} if x=='oak_planks' else {'item':'minecraft:'+x} for x in ingredients],result=dict(id=id)))
    write(data/f'loot_table/blocks/{name}.json',dict(type='minecraft:block',pools=[dict(rolls=1,entries=[dict(type='minecraft:item',name=id)],conditions=[dict(condition='minecraft:survives_explosion')])]))
    write(data/f'advancement/recipes/{name}.json',dict(parent='minecraft:recipes/root',criteria={'stick':dict(trigger='minecraft:inventory_changed',conditions={'items':[{'items':'minecraft:stick'}]})},rewards={'recipes':[id]}))
    for lang,title in [('ja_jp',ja),('en_us',en)]:
        path=assets/f'lang/{lang}.json'
        strings=json.loads(path.read_text())
        strings['block.principia_weather.'+name]=title
        write(path,strings)
