"""Hyades minion model: one source for preview (Java block model), later .bbmodel / Bedrock geo / per-bone Java models."""
import json, random
from PIL import Image

NAVY="#0F1E3D"; BLUE="#1F4E8C"; SKY="#6EC1EA"; GOLD="#F6B83D"; ORANGE="#F2843A"
SKIN="#bfe6f5"; SKIN_D="#9fd0e6"; WHITE="#ffffff"; BROWN="#6b4a2e"; DBROWN="#3b2a1c"; STRAW="#e8c866"; STRAW_D="#c9a646"

def hexc(h): h=h.lstrip('#'); return tuple(int(h[i:i+2],16) for i in (0,2,4))+(255,)

class Tex:
    """64x64 atlas: 4x4 swatches from (0,32) on, painted regions on top."""
    def __init__(s): s.img=Image.new("RGBA",(64,64),(0,0,0,0)); s.sw={}; s.next=0; s.rng=random.Random(7)
    def swatch(s,color,noise=10):
        if color in s.sw: return s.sw[color]
        i=s.next; s.next+=1; x=(i%16)*4; y=32+(i//16)*4
        r,g,b,_=hexc(color)
        for dx in range(4):
            for dy in range(4):
                n=s.rng.randint(-noise,noise); s.img.putpixel((x+dx,y+dy),(max(0,min(255,r+n)),max(0,min(255,g+n)),max(0,min(255,b+n)),255))
        s.sw[color]=(x+0.5,y+0.5,x+3.5,y+3.5); return s.sw[color]
    def paint(s,x,y,rows,pal):
        for j,row in enumerate(rows):
            for i,c in enumerate(row):
                if c!='.': s.img.putpixel((x+i,y+j),hexc(pal[c]))
        return (x,y,x+len(rows[0]),y+len(rows))

def uv(r): return [round(v/4,4) for v in r]

def box(name,frm,to,faces,rot=None):
    e={"name":name,"from":frm,"to":to,"faces":{f:{"uv":uv(r),"texture":"#0"} for f,r in faces.items()}}
    if rot: e["rotation"]=rot
    return e
def solid(name,frm,to,color,tex,overrides=None):
    s=tex.swatch(color); f={k:s for k in ("north","south","east","west","up","down")}
    if overrides: f.update(overrides)
    return box(name,frm,to,f)

FACE=["SSSSSSSS","SSSSSSSS","SSSSSSSS","SWNSSWNS","SNNSSNNS","PSSSSSSP","SSMMMMSS","SSSMMSSS"]
FACE_PAL={"S":SKIN,"G":GOLD,"g":"#ffe08a","W":WHITE,"N":NAVY,"P":"#f4b3c0","M":"#2a3a66"}

def straw_hat(t):
    return [solid("hat_brim",[2.5,14.5,2.5],[13.5,15.25,13.5],STRAW,t),
            solid("hat_crown",[4.5,15.25,4.5],[11.5,18,11.5],STRAW_D,t),
            solid("hat_band",[4.4,15.25,4.4],[11.6,15.9,11.6],ORANGE,t)]
def beanie(color,pom):
    def f(t):
        e=[solid("beanie",[3.75,13.5,3.75],[12.25,16.6,12.25],color,t)]
        if pom: e.append(solid("pom",[7,16.6,7],[9,18,9],"#fff6e8",t))
        return e
    return f
def bandana(t):
    return [solid("bandana",[3.8,14,3.8],[12.2,16.3,12.2],SKY,t),
            solid("knot",[7,13,2.8],[9,14.5,3.8],SKY,t)]
def hoe(t):
    return [solid("hoe_stick",[3.5,0.5,8.5],[4.5,9,9.5],BROWN,t),
            solid("hoe_head",[3.5,8,9.5],[4.5,9,11.5],"#b8bcc4",t)]
def axe(t):
    return [solid("axe_stick",[3.5,0.5,8.5],[4.5,9,9.5],BROWN,t),
            solid("axe_head",[3.25,6.5,9.5],[4.75,9,11.5],"#c8ccd4",t)]
def shears(t):
    return [solid("shears_blade",[3.5,0.5,8.5],[4.5,3,9.5],"#c8ccd4",t),
            solid("shears_grip",[3.25,3,8.25],[4.75,4.5,9.75],ORANGE,t)]
def sickle(t):
    return [solid("sickle_stick",[3.5,1,8.5],[4.5,4,9.5],BROWN,t),
            solid("sickle_blade",[3.5,4,8.5],[4.5,5,11.5],"#c8ccd4",t),
            solid("sickle_tip",[3.5,3,11],[4.5,4,12],"#c8ccd4",t)]

JOBS={
 "farmer":{"colors":(GOLD,BLUE,DBROWN,STRAW),"hat":straw_hat,"tool":hoe,
   "front":["BGGGGB","BGGGGB","BBBBBB","BBccBB","BBBBBB"],"pal":{"B":BLUE,"G":GOLD,"c":"#2c63aa"}},
 "shepherd":{"colors":("#efe8d8","#4a5470",DBROWN,ORANGE),"hat":beanie(ORANGE,True),"tool":shears,
   "front":["SSSSSS","WWSSWW","WBBBBW","WBBBBW","LLLLLL"],"pal":{"S":SKY,"W":"#efe8d8","B":BLUE,"L":BROWN}},
 "lumberjack":{"colors":(ORANGE,BROWN,"#2a1c12",NAVY),"hat":beanie(NAVY,False),"tool":axe,
   "front":["OkSSkO","dddddd","OkOOkO","LLGLLL","OkOOkO"],"pal":{"O":ORANGE,"k":"#a8461c","d":"#a8461c","S":SKIN,"L":DBROWN,"G":GOLD}},
 "harvester":{"colors":("#f3f5f8","#3d4f6e","#2f3a4e",SKY),"hat":bandana,"tool":sickle,
   "front":["WBWWBW","BBBBBB","BGGGGB","BGGGGB","BBBBBB"],"pal":{"W":"#f3f5f8","B":BLUE,"G":GOLD}},
}
