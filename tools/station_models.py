"""Bake the homestead furniture into ordinary Forge block models. No per-frame renderer."""
from pathlib import Path
import argparse
import json

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/witchery"
MODELS = ASSETS / "models/block"
STATES = ASSETS / "blockstates"
FACES = ("down", "up", "north", "south", "west", "east")
BRASS, WOOD, OAK, COPPER = "gold_block", "dark_oak_planks", "spruce_planks", "copper_block"
DARK, ROCK, BONE = "polished_blackstone_bricks", "deepslate_tiles", "bone_block_side"
LIGHT, FLAME, SEA, GLASS = "ochre_froglight_side", "shroomlight", "sea_lantern", "glass"
VIOLET, BLUE, RED = "amethyst_block", "lapis_block", "red_nether_bricks"


class Model:
    def __init__(self, name, base=WOOD):
        self.name = name
        self.elements = []
        self.materials = [base]

    def box(self, part, x, y, z, u, v, w, tilt=None, lit=False, full=False):
        if not (0 <= x < u <= 16 and 0 <= y < v <= 16 and 0 <= z < w <= 16):
            raise ValueError((self.name, part, x, y, z, u, v, w))
        if part not in self.materials:
            self.materials.append(part)
        face = dict(texture="#" + str(self.materials.index(part)))
        if full:
            face["uv"] = [0, 0, 16, 16]
        if lit:
            face["forge_data"] = {"block_light": 15, "sky_light": 15}
        e = {"from": [x, y, z], "to": [u, v, w], "faces": dict.fromkeys(FACES, face)}
        if tilt:
            axis, angle, *origin = tilt
            e["rotation"] = dict(axis=axis, angle=angle, origin=origin)
        if lit:
            e["shade"] = False
        self.elements.append(e)

    def slab(self, material, y, h, inset, **kw):
        self.box(material, inset, y, inset, 16-inset, y+h, 16-inset, **kw)

    def posts(self, material, start, end, inset=1, size=2):
        for x in (inset, 16-inset-size):
            for z in (inset, 16-inset-size):
                self.box(material, x, start, z, x+size, end, z+size)

    def candle(self, x, y, z, height, wax="white_terracotta", color=FLAME):
        self.box(BRASS, x-.9, y, z-.9, x+.9, y+.5, z+.9)
        self.box(wax, x-.6, y+.5, z-.6, x+.6, y+height, z+.6)
        self.box(color, x-.32, y+height, z-.32, x+.32, y+height+1, z+.32, lit=True)

    def ring(self, material, lo, hi, i, t=1):
        for z in (i, 16-i-t):
            self.box(material, i, lo, z, 16-i, hi, z+t)
        for x in (i, 16-i-t):
            self.box(material, x, lo, i+t, x+t, hi, 16-i-t)

    def build(self):
        textures = {str(i): "minecraft:block/"+m for i, m in enumerate(self.materials)}
        textures["particle"] = "#0"
        data = dict(parent="minecraft:block/block", render_type="minecraft:cutout", textures=textures,
                    display={"gui": dict(rotation=[30, 45, 0], scale=[.69, .69, .69])})
        header = json.dumps(data, indent=2)[:-2]
        elements = ",\n".join("    "+json.dumps(el, separators=(",", ":")) for el in self.elements)
        return header+',\n  "elements": [\n'+elements+'\n  ]\n}\n'


def hearth():
    m = Model("covenant_hearth", "bricks")
    b = m.box
    b("stone_bricks", 0, 0, 1, 16, 2, 16)
    b("bricks", 1, 2, 1, 15, 11, 4)
    for x in (1, 12):
        b("bricks", x, 2, 4, x+3, 11, 12)
        b("polished_andesite", x-.5, 2, 4, x+3.5, 3, 12.5)
    b("bricks", 1, 9, 4, 15, 11, 12)
    b(WOOD, 0, 11, 0, 16, 12, 13)
    b("bricks", 4, 12, 2, 12, 15, 9)
    b(ROCK, 3, 15, 1, 13, 15.75, 10)
    b(DARK, 6, 15.75, 3, 10, 16, 8)
    b("magma", 4, 2, 5, 12, 2.5, 11, lit=True)
    for x,h in ((5,6),(7,7),(9,5.5)):
        b(FLAME, x, 2.5, 6, x+2, h, 9, lit=True)
    for x in (4.5, 10):
        b("spruce_log", x, 2.5, 5, x+1.5, 4, 11)
    b("iron_block", 7.6, 8, 8, 8.4, 9, 8.8)
    b(DARK, 6, 5, 6.5, 10, 7.5, 10.5)
    b("polished_deepslate", 5.5, 7.5, 6, 10.5, 8, 11)
    b("lime_terracotta", 6.5, 8, 7, 9.5, 8.1, 10, lit=True)
    m.candle(2, 12, 10, 3)
    m.candle(14, 12, 10, 2)
    return m


def garden():
    m = Model("greenhouse", "moss_block")
    b = m.box
    m.slab(OAK, 0, 2, 0)
    m.ring("oxidized_copper", 2, 3, 0)
    m.slab("farmland_moist", 2, 1, 1)
    m.posts("weathered_copper", 3, 11, 0, 1)
    for x,z,h,leaf,flower in [(4,5,9,"green_wool","purple_wool"), (11,5,8,"moss_block","red_wool"),
                              (6,11,7,"lime_wool","yellow_wool"), (12,11,6,"green_wool","white_wool")]:
        b("green_terracotta", x-.5, 3, z-.5, x+.5, h, z+.5)
        for sign in [-1,1]:
            b(leaf, x-1+sign*1.15, h-2.5, z-1, x+1+sign*1.15, h-1.5, z+1, ("z",sign*22.5,x,h-2,z))
        b(flower,x-1,h-.5,z-1,x+1,h+1,z+1)
    b(GLASS,.12,3,.12,15.88,10,15.88, full=True)
    m.ring(COPPER, 10, 11, 0)
    for left in (True, False):
        tilt = ("z",22.5 if left else -22.5,8,14,8)
        x,u = (0,8) if left else (8,16)
        b(GLASS, x, 13.5, 1, u, 14, 15, tilt, full=True)
        for z in [0, 7.5, 15]:
            b("weathered_copper", x, 13.25, z, u, 14.25, z+1, tilt)
    b(COPPER,7.4,13.7,0,8.6,15,16)
    return m


def observatory():
    m = Model("observatory", BLUE)
    b = m.box
    m.slab("polished_deepslate",0,1,2)
    m.slab(BLUE,1,1,3)
    m.ring(BRASS,2,2.4,3)
    for axis in ("x","z"):
        for sign in (-1,1):
            b(WOOD,7,2,7,9,9,9,(axis,sign*22.5,8,9,8))
    m.slab(COPPER,8,2,5.5)
    def tube(mat,x,u,r):
        b(mat,x,11-r,8-r,u,11+r,8+r,("z",22.5,8,11,8), lit=mat==SEA)
    tube(DARK,0,1,1.5)
    tube(BRASS,1,4,1)
    tube(BLUE,4,11,2)
    tube(BRASS,4,5,2.25)
    tube(COPPER,11,14,2.5)
    tube(BRASS,13.5,14.5,2.75)
    tube(SEA,14.5,15,2)
    b(BRASS,6,10,5,8,12,6)
    return m


def granary():
    m = Model("enchanted_granary", OAK)
    b = m.box
    m.posts(WOOD,0,4)
    m.slab(OAK,3,1,0)
    m.ring("stripped_spruce_log",4,10,1,2)
    for y in (4.5,9):
        m.ring("exposed_copper",y, y+.8,.7)
    b("hay_block_top", 3,6,3,13,10,13, full=True)
    for i,(x,z,h) in enumerate([(4,4,14),(8,4,16),(11,6,13),(5,9,15),(9,9,12)]):
        b("hay_block_side",x-1,10,z-1,x+2,h,z+2)
        b("hay_block_top",x-1.1,h-.5,z-1.1,x+2.1,h,z+2.1)
    b(DARK,6,5,15,10,8,15.5)
    b(BRASS,7,6,15.5,9,7,16)
    return m


def post():
    m = Model("witching_post")
    b = m.box
    m.slab("mossy_stone_bricks",0,2,4)
    m.slab("weathered_copper",2,1,5)
    b("spruce_log",6.5,3,6.5,9.5,15,9.5)
    b("oxidized_copper",6,15,6,10,16,10)
    b(WOOD,0,12,7,16,14,9)
    b(BRASS,2,10,7.5,3,12,8.5)
    b("weathered_copper",.75,9.5,6.5,4.25,10.5,9.5)
    b(LIGHT,1,6,6.75,4,9.5,9.25,lit=True)
    b("weathered_copper",.75,5.5,6.5,4.25,6,9.5)
    for x in [10.5,14]:
        b("iron_block",x,10,7.7,x+.5,12,8.3)
    b(OAK,8.5,5.5,7,16,10.5,9)
    b("birch_planks",9.5,6,9,15,10,9.25)
    b("red_wool",11.5,6.25,9.25,13,7.75,9.5)
    b(BRASS,7,12.4,9.5,9,13.8,10)
    return m


def well():
    m = Model("spirit_well", "prismarine_bricks")
    b = m.box
    m.slab("dark_prismarine",0,2,0)
    m.ring("prismarine_bricks",2,6,1,2)
    m.slab(SEA,2,3,3,lit=True)
    m.ring("oxidized_copper",6,7,.5,2.5)
    for x in (1,13):
        b("stripped_warped_stem",x,7,7,x+2,15,9)
        b(BRASS,x-.25,10,6.75,x+2.25,11,9.25)
    b("dark_prismarine",0,14,6,16,15.5,10)
    b("spruce_planks",3,11.5,7.4,13,12.5,8.6)
    b("iron_block",7.65,9.5,7.65,8.35,11.5,8.35)
    m.slab(OAK,6.5,3,6.5)
    m.ring("iron_block",9,10,6.25,.5)
    m.slab(SEA,9.5,.25,6.75,lit=True)
    return m


def library():
    m = Model("arcane_library")
    b = m.box
    b(WOOD,0,0,1,16,2,15)
    b("bookshelf",1,2,2,15,9,14,full=True)
    for x in (0,14):
        b(WOOD,x,2,1,x+2,9,15)
        b(COPPER,x,4.8,1,x+2,5.6,15)
    b(WOOD,0,9,1,16,10.5,15)
    b("red_wool",1,10.5,2,15,10.8,14)
    for sign in (1,-1):
        tilt = ("z",22.5*sign,8,11.5,8)
        x,u = (8,13) if sign>0 else (3,8)
        b("brown_terracotta", x,11,5,u,11.5,13,tilt)
        b(BONE,x,11.5,5.25,u,12.4,12.75,tilt)
        for z in (7,8.5,10):
            b("brown_wool",x+.9,12.4,z,u-1,12.46,z+.35,tilt)
    b(BRASS,7.75,11,8,8.25,12.6,14.5)
    m.candle(2,10.8,3,4)
    m.candle(13.75,10.8,3,2.6)
    return m


def altar():
    m = Model("grand_altar","chiseled_stone_bricks")
    b = m.box
    m.slab(ROCK,0,2,1)
    m.posts("quartz_pillar",2,8,2,3)
    m.slab(BRASS,7,1,1)
    m.slab("polished_andesite",8,1.5,0)
    b("crimson_planks",5,9.5,0,11,10,16)
    b("red_wool",5,4,15.5,11,8,16)
    b(BRASS,5,3,15.5,11,4,16)
    m.slab(BRASS,10,1,6)
    m.slab(BRASS,11,2,7.25)
    m.slab(BRASS,13,1,6)
    m.ring(BRASS,14,15,5,.75)
    m.slab("redstone_block",14,.5,5.75,lit=True)
    for x in (2,14):
        m.candle(x,9.5,3,5)
        m.candle(x,9.5,6,3)
        m.candle(x,9.5,9,2)
    return m


def forge():
    m = Model("soul_forge",DARK)
    b = m.box
    m.slab(ROCK,0,2,0)
    b(DARK,1,2,1,15,10,8)
    for x in (1,12):
        b(DARK,x,2,8,x+3,10,15)
        b("oxidized_copper",x-.25,6,8,x+3.25,7,15.25)
    b("warped_wart_block",4,2,8,12,8,9)
    b("soul_fire_0",4,2,11,12,9,11.2,lit=True,full=True)
    b(SEA,4,2,9,12,3,14,lit=True)
    for x in [5,7.75,10.5]:
        b("polished_deepslate",x,2,14,x+.5,9,14.5)
    b("polished_blackstone",0,9,0,16,10.5,16)
    b("netherite_block",4,10.5,4,12,11.5,12)
    b("polished_deepslate",6,11.5,5,10,14,11)
    b("netherite_block",2,14,5,14,16,11)
    b("iron_block",.5,14.5,6,2,16,10)
    b(SEA,6.5,12.1,11,9.5,13,11.1,lit=True)
    return m


def chamber():
    m = Model("binding_chamber",RED)
    b = m.box
    m.slab(DARK,0,2,0)
    m.slab(RED,2,1,1)
    m.ring(BRASS,3,3.3,3,.5)
    m.slab("crying_obsidian",3,1,4)
    for x in (1,13):
        b(RED,x,3,6,x+2,14,10)
        for y in (5,11,13):
            b(DARK,x-.35,y,5.65,x+2.35,y+1,10.35)
        b(BONE,x+.5,14,7,x+1.5,16,9)
    for sign in [-1,1]:
        for y in (7,10):
            for step in range(4):
                x=8+sign*(2+step)
                h=y+step*.65*(1 if y==10 else -1)
                b("iron_block",x-.62,h-.45,7.5,x+.62,h+.5,8.5)
    b("crying_obsidian",6,6,6,10,10,10,("z",45,8,8,8))
    b("redstone_block",6.75,6.75,5.9,9.25,9.25,10.1,("z",45,8,8,8),lit=True)
    for x in (3,13):
        for z in (3,13):
            m.candle(x,3,z,3,"black_wool","redstone_block")
    return m


def mirror():
    m = Model("mirror_nexus","obsidian")
    b = m.box
    b("obsidian",1,0,2,15,2,14)
    b("purpur_pillar",2,2,3,14,3,13)
    for y,h,x in [(3,1,4),(4,1,3),(5,1,2),(6,7,1),(13,1,2),(14,1,3),(15,1,4)]:
        b("crying_obsidian",x,y,6,16-x,y+h,10)
        for xx in (x,15-x):
            b(VIOLET,xx,y,5.5,xx+1,y+h,10.5)
    for y,h,x in [(4,1,5),(5,1,4),(6,7,3),(13,1,4),(14,1,5)]:
        b("blue_ice",x,y,5.88,16-x,y+h,10.12,lit=True)
        for xx in (x-.5,16-x):
            b(BRASS,xx,y,5.75,xx+.5,y+h,10.25)
    b("purple_concrete",5,6,10.12,11,13,10.23)
    b("light_blue_stained_glass",4,5,10.23,12,14,10.4,full=True)
    b(SEA,6.5,8,10.41,9.5,11,10.75,("z",45,8,9.5,10),lit=True)
    b(VIOLET,7.25,8.75,10.76,8.75,10.25,11,("z",45,8,9.5,10))
    return m


def pad():
    m=Model("broom_landing_pad", OAK)
    b=m.box
    for z,w,x in [(0,2,4),(2,2,2),(4,8,0),(12,2,2),(14,2,4)]:
        b("stripped_spruce_log",x,0,z,16-x,1.4,z+w)
        b("bamboo_mosaic",x,1.4,z,16-x,2,z+w)
    for sign in (-1,1):
        for i in range(4):
            x=8+sign*(2+i)
            b("quartz_block_side",x-.55,2,5-i*.72,x+.55,2.35,12-i*1.35)
            b(BRASS,x-.55,2,12-i*1.35,x+.55,2.35,12.5-i*1.35)
    b(WOOD,7.55,2,4,8.45,2.4,14)
    b(BRASS,6.85,2,2,9.15,2.45,5)
    for x,z in [(1,8),(15,8),(8,1),(8,15)]:
        b(SEA,x-.75,2,z-.75,x+.75,2.8,z+.75,lit=True)
    return m


def bench(wand):
    m=Model("wand_table" if wand else "broom_bench")
    b=m.box
    m.posts(WOOD,0,10,2,2)
    for x in (2,12):
        b(OAK,x,3,4,x+2,4.5,12)
    b(WOOD,4,3,7,12,4.5,9)
    b("dark_oak_planks" if wand else OAK,0,10,1,16,12,15)
    if wand:
        b("purple_wool",2,12,1,14,12.3,15)
        for x in (2,13):
            b(BRASS,x,12.3,1,x+.65,12.5,15)
        for x in (5,11):
            b(BRASS,x,12.3,6,x+1,13.4,10)
        b("stripped_birch_log",2,13.4,7.6,13,14.2,8.4)
        b(WOOD,2,13.3,7.45,5,14.3,8.55)
        b(VIOLET,12.5,13,7.15,14.5,14.9,8.85,("z",45,13.5,14,8),lit=True)
        m.candle(3.8,12.3,3,2.6)
        b(BLUE,10,12.3,2,12,14,4)
        b(BRASS,10.35,14,2.35,11.65,14.7,3.65)
    else:
        for x in (4,12):
            b(WOOD,x,12,6,x+1,13,11)
        b("stripped_oak_log",1,13,7.5,13,14,8.5)
        for i in range(5):
            b("hay_block_side",10,12.9,5.5+i,15.5-(i%2)*.75,14.75,6.5+i)
        b(COPPER,9.5,12.75,5.25,11,15,10.75)
        b(COPPER,2,12,2,5,14,5)
        b(BONE,2.35,14,2.35,4.65,14.75,4.65)
        b("yellow_terracotta",6,12,2,14,12.5,3.5)
    return m


def ward(i):
    m = Model("gravewatch" + (f"_{i}" if i else ""), DARK)
    b = m.box
    glow = [SEA,"lime_wool",FLAME,VIOLET,"quartz_block_side","purple_wool","cyan_wool",LIGHT][i]
    m.slab(ROCK,0,2,1)
    m.slab(BRASS,2,1,2)
    m.slab(DARK,3,4,4)
    m.ring(glow,4,5,3.8,.25)
    m.slab("polished_deepslate",7,1,3)
    if i == 0:
        m.slab(BONE,8,6,4)
        m.slab(BONE,14,1,5)
        for z in (3.7,12):
            for x in (5,9):
                b(DARK,x,10,z,x+2,12,z+.3)
                b(SEA,x+.55,10.45,z-.08,x+1.45,11.35,z+.38,lit=True)
            for x in (6,7.75,9.5):
                b(DARK,x,8,z,x+.5,9.5,z+.3)
        for x in (2,12):
            b(ROCK,x,10,7,x+2,14,9)
            b(BRASS,x+.5,14,7.5,x+1.5,16,8.5)
    elif i == 1:
        for sign in (-1,1):
            b("moss_block",6,8,6,10,15,10,("z",sign*45,8,9,8))
            b("green_terracotta",7.5,8,7,8.5,16,9,("x",sign*45,8,9,8))
        b("redstone_block",6,10,6,10,14,10,("z",45,8,12,8),lit=True)
    elif i == 2:
        m.slab(RED,8,2,4)
        m.ring(COPPER,10,11,3)
        m.slab("magma",10,1,4,lit=True)
        for x,h in ((5,14),(7,16),(9,13)):
            b(FLAME,x,11,6,x+2,h,10,lit=True)
        b(LIGHT,7,11,7,9,13,10.1,lit=True)
    elif i == 3:
        for angle in (0,45):
            b(VIOLET,5.35,9.35,5.5,10.65,14.65,10.5,("z",angle,8,12,8))
        b(SEA,6.25,10.25,5.35,9.75,13.75,10.65,("z",45,8,12,8),lit=True)
    elif i == 4:
        m.slab(BLUE,8,2,5)
        for x in (4,10):
            b("quartz_pillar",x,10,7,x+2,16,9)
        b("quartz_block_side",5,10,7,11,12,9)
        m.slab(SEA,12.5,1.5,7,lit=True)
    elif i == 5:
        m.slab("obsidian",8,6,5)
        m.slab("crying_obsidian",14,2,6)
        m.ring(BRASS,9,10,4.5,.5)
        b(VIOLET,7,11,4.9,9,13,11.1,("z",45,8,12,8),lit=True)
    elif i == 6:
        m.slab("dark_prismarine",8,2,4)
        m.slab(SEA,10,5,6,lit=True)
        for x in (4,11):
            b("warped_planks",x,10,5,x+1,13,11)
        m.slab("diamond_block",15,1,7,lit=True)
    else:
        m.slab(LIGHT,8,5,5,lit=True)
        m.posts("weathered_copper",8,13,4,1)
        m.slab("oxidized_copper",13,1,4)
        m.slab(BRASS,14,1,5)
        m.slab(ROCK,15,1,7)
    return m


def variant(name, y=0):
    return {"model": "witchery:block/"+name, "y": y}


def files():
    for m in (hearth(), garden(), observatory(), granary(), post(), well(), library(), altar(),
              forge(), chamber(), mirror(), pad(), bench(False), bench(True)):
        variants = {"facing="+d: variant(m.name, i*90) for i,d in enumerate(("south","west","north","east"))}
        yield STATES/(m.name+".json"), json.dumps({"variants":variants},indent=2)+"\n"
        yield MODELS/(m.name+".json"), m.build()
    heads = {}
    for i in range(8):
        m = ward(i)
        heads[f"head={i}"] = variant(m.name)
        yield MODELS/(m.name+".json"), m.build()
    yield STATES/"gravewatch.json", json.dumps({"variants":heads},indent=2)+"\n"


def validate(write=False):
    sources = []
    for path, text in files():
        json.loads(text)
        if write:
            path.write_text(text,encoding="utf-8")
        elif not path.exists() or path.read_text(encoding="utf-8") != text:
            raise ValueError(f"Outdated {path}. Run python3 tools/station_models.py --write")
        sources.append(path.relative_to(ASSETS.parents[1]).as_posix())
    return sources


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write",action="store_true")
    validate(parser.parse_args().write)
    print("Checked fourteen rotating stations and eight Gravewatch heads.")
