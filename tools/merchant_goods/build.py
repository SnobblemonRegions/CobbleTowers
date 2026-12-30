"""The Gilded Merchant's goods as Minecraft models: 47 relics and 3 supplies, each with an outline in the colour of its rarity.

    python build.py [page mod's assets/snobblemon_client]

Writes this mod's item models and textures and, given the folder, the page's copy of the same shapes (towers/goods.json.gz, textures/towers/goods.png).
One unit is one pixel of the wagon (1/32 block): x to the right, y up from the foot, z toward the customer. Boxes only, tilted by 22.5 or 45 degrees.
"""
import gzip,sys
from pathlib import Path
import numpy as np
import json,math,random
from PIL import Image
PAL={"wood":[(46,30,21),(66,44,29),(88,60,39),(112,78,51),(134,96,63)],"dark":[(28,18,15),(40,26,20),(54,35,26),(70,47,34),(88,61,44)],
"gold":[(82,56,22),(128,92,34),(176,134,52),(214,174,82),(244,214,132)],"crimson":[(62,12,18),(92,20,26),(126,28,33),(156,38,40),(184,56,52)],
"paper":[(150,118,70),(184,150,94),(212,182,124),(232,208,154),(246,230,188)],"iron":[(38,38,44),(60,60,68),(86,86,96),(116,116,126),(150,150,160)],
"red":[(92,14,22),(128,24,32),(168,38,42),(200,60,56),(224,96,84)],"teal":[(18,66,70),(28,104,106),(52,150,140),(116,206,186),(170,230,214)],
"violet":[(46,22,70),(66,34,100),(92,50,136),(124,76,172),(160,112,204)],"lilac":[(92,66,128),(122,92,162),(152,122,192),(180,152,214),(208,184,232)],
"yellow":[(112,92,10),(158,134,18),(204,178,30),(232,212,62),(250,240,150)],"lime":[(78,84,8),(112,124,12),(152,170,18),(190,212,40),(228,240,130)],
"silver":[(86,86,100),(118,118,134),(152,152,170),(184,184,202),(216,216,230)],"blue":[(24,52,86),(32,82,132),(40,118,186),(74,152,214),(136,186,238)],
"orange":[(130,52,8),(176,76,8),(224,108,16),(250,146,48),(255,190,110)],"mist":[(150,164,196),(178,190,216),(204,214,234),(226,234,246),(246,250,255)],"copper":[(92,46,26),(134,72,40),(182,106,64),(222,150,104),(246,190,150)],"bone":[(150,140,116),(186,176,150),(216,208,184),(238,232,212),(252,248,236)],"glass":[(98,150,168),(134,188,204),(172,218,230),(206,238,246),(236,252,255)],
"aqua":[(56,124,168),(84,158,200),(120,190,226),(158,216,242),(200,238,252)],"green":[(26,84,40),(40,116,52),(62,150,70),(98,186,98),(150,220,140)],"leaf":[(20,62,32),(30,86,40),(44,112,52),(64,140,68),(92,168,90)],"pink":[(112,52,140),(146,76,180),(182,108,216),(212,148,240),(236,190,255)],
"leather":[(54,32,24),(76,46,32),(102,64,44),(128,84,58),(156,108,78)],"sack":[(88,72,50),(116,98,70),(146,126,94),(174,154,118),(202,184,146)],"flame":[(224,108,16),(248,146,36),(255,190,64),(255,222,112),(255,244,176)],"bolt":[(230,180,60),(250,214,84),(255,236,130),(255,246,176),(255,252,220)],"glowy":[(224,232,240),(236,242,248),(246,250,255),(252,254,255),(255,255,255)],
"shell":[(160,112,104),(196,146,136),(226,182,170),(244,208,196),(255,230,220)],"old":[(74,62,30),(104,88,44),(138,120,64),(172,152,88),(204,186,122)],"black":[(12,9,18),(18,14,26),(24,18,34),(32,24,44),(44,34,58)],"glow":[(120,210,220),(150,232,236),(180,246,244),(214,252,250),(244,255,255)]}
INK={'K':(20,14,24),'y':(255,240,150),'v':(140,86,200),'n':(72,160,80),'b':(64,134,204),'k':(74,46,34),'r':(168,38,42),'g':(214,174,82),'G':(244,214,132),'d':(128,92,34),'w':(246,230,188),'o':(224,108,16)}
CLOTH={"crimson","violet","lilac"}
models={}; cur=None
def new(n): global cur; cur=models.setdefault(n,[])
def b(x0,y0,z0,w,h,d,m,rot=None,art=None): cur.append(dict(a=(x0,y0,z0),b=(x0+w,y0+h,z0+d),m=m,rot=rot,art=art)); assert w>0 and h>0 and d>0
def c(y,w,h,d,m,x=0,z=0,**k): b(x-w/2,y,z-d/2,w,h,d,m,**k)          # a box centred on x and z

new('war_banner')
c(0,9,1,8,'gold',x=-6); c(1,6,1,6,'dark',x=-6); c(2,2,17,2,'wood',x=-6); c(19,3,3,3,'gold',x=-6)
b(-5,17,-1,16,1,2,'wood'); b(11,16.5,-1.5,1,2,3,'gold')
EMB=["  gggg  "," gG  dg ","gG rr dg","g rrrr d","g rwwr d","gg rr dd"," gg  dd ","  gddd  "]
for i,(z,l) in enumerate(((0,11),(.6,12),(1,13),(1,13),(.6,12),(0,11),(-.4,10))):
    x=-4+i*2.1; b(x,17-l,z,2.1,l,1,'crimson'); b(x-.02,17-l-1,z-.1,2.14,1.6,1.2,'gold')
b(-.8,7,1.7,8,8,.8,'crimson',art=EMB)
new('blood_pact')
T=('x',-22.5,(0,0,3)); L=[" kkkkkkkk ","          "," kkkkkkk  ","          "," kkkkkkkk ","          "," kkkkk    ","          "," r rr     "," rr r r   ","          ","          ","          ","          "]
b(-7,3,2,14,17,1,'paper',rot=T,art=["  "+l+"  " for l in L]); 
for y in(1,19): b(-8,y,1,16,3,3,'paper',rot=T); b(-10,y+.5,1.5,2,2,2,'gold',rot=T); b(8,y+.5,1.5,2,2,2,'gold',rot=T)
b(2,-0,3.5,2,5,.6,'red',rot=T); b(5,-0,3.5,2,4,.6,'red',rot=T); b(1.5,4,3,6,4,1.4,'red',rot=T); b(2.5,3,3,4,6,1.4,'red',rot=T); b(3.5,5,4.4,2,2,.4,'crimson',rot=T)
new('veil_of_mist')
c(19,8,1,6,'lilac'); c(16,10,3,8,'lilac'); c(1,10,15,7,'violet')
for i in range(7):                                                       # folds: each hangs in three steps, wider and further out toward the foot
    k=i-3; f=1.0 if i%2 else 0; m='lilac'; l=(1,3,1,2,1,3,1)[i]
    for y,h,w,z in((12,5,1.62,3.4),(6.5,5.5,1.9,4.4),(l,6.5-l,2.2,5.4)): b(k*w-w/2,y,z+f-2,w+.02,h,2.4,m)
for q in(-1,1):
    for i,(y,h,o) in enumerate(((12,5,5),(6.5,5.5,6),(1.5,5,7))): c(y,2,h,8+i,'lilac',x=q*(o-.6),z=-.4)
for x,z,w,d in((-6.5,6.6,9,3),(5.5,7.4,10,2.4),(9,2,4,7),(-9.6,1,4,6)): c(0,w,1.4,d,'mist',x=x,z=z)
c(1.4,5,1,2,'mist',x=-6,z=6.6); c(1.4,4,1,1.6,'mist',x=7,z=7.2)
new('withering_thorns')
def twig(x,y,l,a,t=2,m='wood',z=0): y=y if y<1 else y-3; b(x-t/2,y,z-t/2,t,l,t,m,rot=('z',a,(x,y,z)))
b(-7,0,-1.2,10,1.8,2.4,'dark'); b(-3.6,0,-5,2.4,1.6,10,'dark')
twig(-2.4,.6,11,-22.5,3); twig(1.6,12.6,11,22.5,2.4); twig(-.6,5.4,10,45,2,z=.6); twig(1.4,9.6,10,-45,2,z=.5); twig(.4,17.6,7,-45,1.8,'dark',z=-.5); twig(4.6,12.6,5,22.5,1.6,'dark',z=.6)
for x,y,z in((-8.2,12.4,.6),(8.8,16.4,.5),(-2,23.2,0),(5.6,22.2,-.5)): c(y-3,3,3,3,'gold',x=x,z=z); c(y,1,1,1,'dark',x=x,z=z)
for x,y,a in((-1,4,-45),(1,8,45),(2.2,12,-45),(1.2,16,45),(-.4,19.6,-22.5),(-4,9,22.5),(-5.8,11,-22.5),(5,13,-22.5),(3.2,20,0),(-5,1.6,22.5)): y=max(1,y-3); b(x-.5,y,-.2,1,3.6,1,'paper',rot=('z',a,(x,y,.3)))
def spray(body,head,trig,stripe,band):
    c(0,9,1,8,body); c(1,10,11,9,body); c(12,8,2,7,body); c(14,4,2,4,head)
    b(-4,16,-2.5,8,5,5,head); b(-7,18,-1.5,3,2,3,head); b(-8,18,-1.5,1,2,3,stripe); c(21,5,1,3,head); b(4,14.5,-1.5,2,5,3,head)
    b(-4.4,11.6,-1,1.4,5,2,trig,rot=('z',-22.5,(-3.6,16,0)))
    if band: c(3,10.6,5,9.6,band); b(-3,4,4.8,6,3,.4,stripe)
    else: b(-3.5,2,4.5,2,9,.4,stripe); b(.5,2,4.5,1,9,.4,stripe)
new('full_heal'); spray('yellow','lime','orange','paper',None)
new('max_potion'); spray('silver','silver','blue','mist','blue')
Q=["  gggg  "," gGGGGd "," gG  Gd ","     Gd ","    Gd  ","   Gd   ","   Gd   ","        ","   Gd   ","   gd   "]
new('mystery_bag')
c(0,14,2,12,'violet'); c(2,18,10,15,'violet',art=Q); c(12,15,2,13,'violet'); c(13,11,2,9,'violet'); c(15,7,2,6,'gold'); c(17,10,2,8,'violet'); c(19,12,1.5,10,'violet')
b(1.4,11.6,4.4,1.6,4.6,3,'gold'); b(-1,15,2.6,4,2.4,1.6,'gold')
for x,z,h in((-2.6,1,3),(1.6,-1,4),(0,2.4,2)): c(19.5,2,h,2,'glow',x=x,z=z)

# ---- the rest of the relics
def disc(y,r,z,d,m,x=0,step=2,**k):
    rows=[]
    for j in range(-r,r):
        w=max(1,round(math.sqrt(r*r-(j+.5)**2)*2/step)*step/2)
        if rows and rows[-1][0]==w: rows[-1][2]+=1
        else: rows.append([w,j,1])
    for w,j,h in rows: b(x-w,y+j,z,2*w,h,d,m,**k)
def ball(y,s,m,x=0,z=0,**k): c(y,s-2,1,s-2,m,x=x,z=z,**k); c(y+1,s,s-2,s,m,x=x,z=z,**k); c(y+s-1,s-2,1,s-2,m,x=x,z=z,**k)
def stand(w=9,d=7): c(0,w+2,1,d,'dark'); c(1,w,1,d-2,'wood')
def pic(x,y,z,art,m,d=.5,**k): b(x-len(art[0])/2,y,z,len(art[0]),len(art),d,m,art=art,**k)
BOLT=["   yyy ","  yyy  "," yyy   ","yyyyyy ","  yyy  "," yyy   "," yy    "," y     "]
new('adrenaline_vial')
c(0,12,1,8,'glass'); c(1,14,9,10,'red'); c(10,14,3,10,'glass'); c(13,10,2,7,'glass'); c(15,5,3,5,'glass'); c(18,6,3,6,'wood'); pic(0,1.6,5,BOLT,'red')
new('berserkers_mask')
stand(8); c(2,8,2,4,'red'); c(4,14,9,5,'red'); c(13,10,2,4.4,'red'); c(15,6,1,3.6,'red')
for q in(-1,1): b(q*7-1.5,10.6,-1.5,3,5,3,'bone',rot=('z',-q*45,(q*6,11,0))); b(q*9.4-1.2,13,-1.2,2.4,7,2.4,'bone',rot=('z',-q*22.5,(q*9,14,0))); b(q*3.6-2.4,9.6,2.2,4.8,1.6,1.8,'crimson',rot=('z',q*22.5,(q*3.6,10.4,3)))
pic(0,8,2.5,["KKK    KKK","KwK    KwK"],'red',.4); b(-1,7,2.5,2,3,1.6,'crimson'); pic(0,4,2.5,["KKKKKKKKKK","wKwKwwKwKw","wwwwwwwwww"],'bone',.9); b(-1,13.4,1.6,2,2,1.4,'gold')
new('clockwork_heart')
stand(8); c(2,2,2,4,'copper'); c(4,6,2,5,'copper'); c(6,10,2,6,'copper'); c(8,14,3,6,'copper'); c(11,16,4,6,'copper')
for q in(-1,1): c(15,7,2,6,'copper',x=q*4.4); c(17,5,1,5,'copper',x=q*4.4)
disc(11,5,3,1.2,'gold'); disc(11,3,4.2,.6,'dark'); disc(11,2,4.8,.8,'red')
for x,y in((-1,16),(-1,4.4),(4.6,10),(-6.6,10)): b(x,y,3,2,1.8,1.2,'gold')
b(8,12,-1,4,1.6,1.6,'iron'); b(12,10,-1,1.6,5.6,1.6,'iron')
new('cursed_doubloon')
stand(9); disc(12,10,-1.5,3,'violet'); disc(12,9,-2,4,'old'); disc(12,7,2,.6,'old')
pic(0,6.4,2.6,[" wwwwww ","wwwwwwww","wKKwwKKw","wKvwwvKw","wwwKKwww"," wwwwww "," wKwwKw "," wKwwKw "],'bone',1.2)
new('ember_brand')
stand(8); c(2,4,3,4,'gold'); c(5,2.4,5,2.4,'wood'); c(10,11,2,3,'iron'); c(10.4,3,1.4,4,'red'); c(12,4,9,1.6,'flame'); c(21,3,2,1.5,'flame'); c(23,1.4,1.4,1.4,'flame'); b(-.6,12,-1,1.2,9,2,'orange')
new('ember_of_rebirth')
c(0,9,2,8,'iron'); c(2,13,2,10,'iron'); c(4,16,2,12,'silver'); c(5.4,13,1,9,'dark')
c(6,9,2,5,'orange'); b(-3,8,-2,8,4,4,'flame'); b(-1,12,-2,7,4,4,'flame'); b(1,16,-1.6,4.6,3,3.2,'flame'); b(2.4,19,-1,2.4,3,2,'flame'); b(-5,8,-1,2,3,2,'orange'); b(5,8.4,-1,1.4,8,2,'orange'); b(-3.4,12,-1,2.4,2,2,'orange'); b(0,9,2,3,5,.6,'glowy')
new('executioners_mark')
stand(8); 
for i,w in enumerate((3,6,9,12,15,18,20,18,15,12,9,6,3)): c(2+i*1.5,w,1.5,2.6,'paper')
disc(12,6,1.3,.7,'red'); disc(12,4,2,.6,'paper'); disc(12,2,2.6,.6,'red',step=1); c(11,2,2,1.4,'crimson',z=3.4); c(21.8,2.4,2.2,1.6,'gold')
for x,y,w,h in((-9,11.6,2.6,.8),(6.4,11.6,2.6,.8),(-.4,3,.8,2.4),(-.4,18.8,.8,2.4)): b(x,y,1.3,w,h,.5,'dark')
new('gale_banner')
c(0,9,1,8,'gold',x=-6); c(1,6,1,6,'dark',x=-6); c(2,2,17,2,'wood',x=-6); c(19,3,3,3,'gold',x=-6)
for i,(z,y0,h) in enumerate(((0,9,10),(.6,9,10),(1,8.6,10),(.8,8.4,10),(.2,8.6,10),(-.4,9,10))): b(-5+i*2.2,y0,z-.5,2.24,h,1.2,'blue')
b(8.2,8.6,-.9,3,3,1.2,'blue'); b(8.2,15.8,-.9,3,3,1.2,'blue')
pic(.2,10.4,1.7,["  wwww  "," w    w ","w      w","w  ww  w","w  ww  w","w      w"," w    w ","  wwww  "],'blue',.6)
new('gamblers_coin')
stand(9); disc(12,10,-1.5,3,'gold'); disc(12,8,1.5,.6,'old')
pic(-.0,6,1.9,["      G      ","     GGG     ","     GGG     ","    GGGGG    ","GGGGGGGGGGGGG"," GGGGrrrGGGG ","  GGGrrrGGG  ","   GGrrrGG   ","   GGGGGGG   ","  GGGG GGGG  ","  GG     GG  "," GG       GG "],'old',.7)
new('giant_slayer')
c(0,10,1,7,'dark'); c(1,7,1,5,'wood'); c(2,2.4,18,2.4,'wood',x=-2); c(4,2.8,4,2.8,'dark',x=-2); c(15,3.4,4,3.4,'gold',x=-2); c(20,2.6,1.6,2.6,'iron',x=-2)
b(-.4,13.6,-1,4,7,2,'iron'); b(3.6,12,-.8,3,10,1.6,'silver'); b(6.6,10.4,-.6,2.6,12,1.2,'silver'); b(9.2,9.6,-.4,1,12.6,.8,'mist'); b(-6.6,15.4,-1,3,3,2,'iron')
new('gilded_tooth')
for q in(-1,1): c(0,3,3,4,'gold',x=q*4.4); c(3,4.4,4,6,'gold',x=q*4.4); c(7,5.6,3,7,'gold',x=q*3.8); c(20,5,2,7,'gold',x=q*4)
c(10,14,3,8,'gold'); c(13,16,7,9,'gold'); disc(14,3,4.5,1,'green',step=1); b(-6,13,4.5,1.2,6,.4,'glowy')
new('glass_cannon')
for z in(-5,3.4): disc(6,6,z,1.6,'wood'); disc(6,2,z-.3,2.2,'gold')
b(-6,5,-3.4,12,2,6.8,'dark'); T=('z',22.5,(0,8,0)); b(-9,7,-3,20,6,6,'glass',rot=T); b(-10.4,8.4,-1.6,1.4,3.2,3.2,'gold',rot=T); b(-6,6.6,-3.4,1.6,6.8,6.8,'gold',rot=T); b(3,6.6,-3.4,1.6,6.8,6.8,'gold',rot=T); b(11,6.4,-3.6,2,7.2,7.2,'glass',rot=T); b(13,8.4,-1.6,.4,3.2,3.2,'black',rot=T)
new('golden_idol')
c(0,15,2,10,'silver'); c(2,12,1.6,8,'iron'); c(3.6,10,2,7,'gold'); c(5.6,8,6,6,'gold'); c(11.6,7,1,5,'gold'); c(12.6,9,6,7,'gold')
for q in(-1,1): b(q*5-1,6,-1.4,2,5,3,'gold',rot=('z',q*22.5,(q*4.4,11,0))); c(18.6,2,1.4,2,'gold',x=q*3); c(20,1,1,1.4,'gold',x=q*3.4)
pic(0,13.4,3.5,["dddddddd"," rr  rr ","        ","  dddd  "],'gold',.3); disc(8.4,1,3,.8,'green',step=1)
new('guardian_ward')
stand(8)
for y,w,h in((2,3,2),(4,7,2),(6,11,2),(8,15,3),(11,17,8),(19,13,1.6),(20.6,7,1.4)): c(y,w,h,3,'silver')
for y,w,h in((5,4,2),(7,8,2),(9,11,3),(12,13,6),(18,9,1.4)): c(y,w,h,1,'red',z=1.8)
b(-1,5,2,2,14,1,'gold'); b(-5.6,13,2.1,11.2,2,1,'gold'); disc(14,2,3,.9,'blue',step=1)
new('healing_bell')
c(0,4,2,4,'iron'); c(2,17,2,13,'gold'); c(4,14,2,11,'gold'); c(6,11,6,9,'gold'); c(12,11.6,1,9.6,'old'); c(13,9,4,8,'gold'); c(17,5,2,5,'gold')
b(-2.4,19,-.8,1.4,2.6,1.6,'iron'); b(1,19,-.8,1.4,2.6,1.6,'iron'); b(-2.4,21.6,-.8,4.8,1.2,1.6,'iron'); b(-1,6.4,4.5,2,6,.8,'red'); b(-3,8.4,4.6,6,2,.8,'red')
new('hunters_compass')
stand(9); disc(11,9,-2,4,'gold'); disc(11,7,2,.4,'paper'); b(-.7,11.8,2.6,1.4,5,.6,'red'); b(-.7,5.4,2.6,1.4,5,.6,'iron'); c(10,2,2,1.2,'gold',z=3)
for x,y in((-5.8,10.6),(5,10.6),(-3.8,15),(3,15),(-3.8,6),(3,6)): b(x,y,2.4,.8,.8,.3,'dark')
b(-1.8,20,-.7,1.2,2.4,1.4,'gold'); b(.6,20,-.7,1.2,2.4,1.4,'gold'); b(-1.8,22.4,-.7,3.6,1,1.4,'gold')
new('kindling_fuse')
for x,z,h,m in((-4,1.6,14,'wood'),(-.6,2.4,16,'dark'),(3,1.8,13,'wood'),(-2.6,-1.8,17,'wood'),(1.4,-2,15,'dark')): c(0,3.4,h,3.4,m,x=x,z=z)
c(4,12,1.4,9,'paper'); c(10,12,1.4,9,'paper'); b(-.4,16,1.8,1,3,1,'paper'); b(-.4,18.6,1.8,4,1,1,'paper'); ball(17.6,4,'orange',x=4.6,z=2.3); c(18.4,2.4,2.4,4.6,'flame',x=4.6,z=2.3)
new('lucky_charm')
stand(8); c(2,1.4,4,1.4,'green',x=.6)
for x,y in((-4.6,8.6),(4.6,8.6),(-4.6,17),(4.6,17)): disc(y,4,-1.2,2.4,'green',x=x); b(x-.5,y-1.6,1.2,1,3.2,.3,'leaf',rot=('z',45 if x*(y-13)<0 else -45,(x,y,1.2)))
c(11,4,4,3.4,'leaf'); b(-1.6,20.6,-.6,1,2.4,1.2,'gold'); b(.6,20.6,-.6,1,2.4,1.2,'gold'); b(-1.6,22.8,-.6,3.2,1,1.2,'gold')
new('lullaby_box')
c(0,18,2,12,'dark'); c(2,17,8,11,'wood'); c(10,18,1.2,12,'dark'); b(8.5,5,0,3,1.4,1.4,'gold'); b(11,5,-.1,1.4,4,1.6,'gold')
pic(0,3,5.5,["  gGg   "," gG     "," gG     "," gG     "," gGg  g ","  gGGg  "],'dark',.6)
T=('x',-22.5,(0,11,-6)); b(-9,11.2,-7,18,9,1.8,'dark',rot=T); b(-7.4,12.4,-5.2,14.8,6.6,.5,'blue',rot=T); c(11.2,10,1.6,4,'gold',z=1)
for i in range(4): b(-4+i*2.2,12.8,.4,1.2,.8+i%2*.6,1.2,'copper')
new('misers_lockbox')
c(0,17,1.4,13,'iron'); c(1.4,16,9,12,'silver'); c(10.4,17,1.2,13,'iron'); c(11.6,16,4,12,'silver'); c(15.6,14,1,10,'iron'); c(16.6,6,1.4,4,'gold'); c(18,4,2,3,'gold')
for x in(-8.2,6.6): b(x,1.4,5,1.6,9,1.4,'gold')
b(-3,3,6,6,5.4,1.2,'gold'); b(-2.4,8.4,6.2,1.2,3,.8,'gold'); b(1.2,8.4,6.2,1.2,3,.8,'gold'); b(-2.4,11.4,6.2,4.8,1,.8,'gold'); b(-.8,4,7.2,1.6,3,.3,'black')
new('numbing_frost')
stand(8); O=(0,12.6,0); b(-1,2,-1,2,21,2,'glass')
for a in(22.5,-22.5): b(-10.4,11.6,-.92+a/400,20.8,2,1.9,'glass',rot=('z',a,O))
for s_ in(-1,1):
    for q in(-1,1): b(-.7,12.6+s_*6 if s_>0 else 2.2,-.7+q/50,1.4,4.4,1.4,'glowy',rot=('z',q*45*s_*(1 if s_>0 else 1),(0,12.6+s_*6,0)) if s_>0 else ('z',q*45,(0,6.6,0)))
    for a in(22.5,-22.5): b(s_*7-.7,10,-.6+a/300,1.4,5.2,1.3,'glowy',rot=('z',a,O)); b(s_*4.4-.6,11,-.5+a/300,1.2,3.2,1.2,'glowy',rot=('z',a,O))
disc(12.6,3,1,.7,'aqua',step=1); disc(12.6,2,1.7,.7,'blue',step=1)
new('oaken_buckler')
stand(9); disc(12,10,-1.4,2,'iron'); disc(12,9,.6,1,'wood')
for x in(-5.4,-1.8,1.6,5): b(x-.3,4.6 if abs(x)>4 else 3.4,1.6,.7,14.8 if abs(x)>4 else 17.2,.3,'dark')
disc(12,4,1.9,1,'silver'); disc(12,2,2.9,1.2,'mist',step=1)
for x,y in((-6,17),(5,17),(-6,6),(5,6)): b(x,y,1.6,1.2,1.2,.6,'gold')
new('oracles_bone')
stand(8); T=('z',-22.5,(0,12,0)); b(-1.6,6,-1.4,3.2,12,2.8,'bone',rot=T)
for y in(3,17): b(-4.2,y,-2,4.2,4,4,'bone',rot=T); b(0,y+(-.6 if y<9 else .6),-1.9,4.2,4,3.8,'bone',rot=T)
for y in(8,11,14): b(-1,y,1.4,2,1,.4,'violet',rot=T)
new('overclock_gear')
stand(9); disc(12,8,-1.6,3.2,'copper')
for a in(0,45): 
    for s in(-1,1): b(-1.7,12+(8 if s>0 else -10),-1.4,3.4,2,2.8,'copper',rot=('z',a,(0,12,0))); b((8 if s>0 else -10),10.3,-1.4,2,3.4,2.8,'copper',rot=('z',a,(0,12,0)))
disc(12,5,1.6,.6,'wood'); disc(12,4,2.2,.7,'orange'); disc(12,2,2.9,.6,'glowy',step=1)
new('prism_shard')
stand(8)
for i,w in enumerate((4,5,6,7,8,9,10,11,11,9,7,5,3,1.4)):
    y=2+i*1.6; d=w*.62; f=w/2; c(y,w,1.6,2*d*.8,'blue') 
    b(0,y,d*.8,f*.96,1.6,.5,'green' if i<9 else 'pink'); b(-f*.96,y,d*.8,f*.96,1.6,.35,'aqua' if i>8 else 'blue')
b(-3.6,9.6,6.1,1,4.6,.3,'glowy')
new('rangers_spyglass')
for z in(-2.4,1.2): b(-8,0,z,1.4,6,1.4,'dark'); b(4,0,z,1.4,10,1.4,'dark')
b(-8,0,-2.4,13.4,1,5,'dark'); T=('z',22.5,(-7,6,0)); b(-9,5,-2,6,4,4,'wood',rot=T); b(-10.4,4.6,-2.4,1.4,4.8,4.8,'iron',rot=T); b(-3,4.6,-2.4,7,4.8,4.8,'gold',rot=T); b(3.4,4.2,-2.8,1.6,5.6,5.6,'old',rot=T); b(5,4,-3,6,6,6,'gold',rot=T); b(11,3.6,-3.4,1.4,6.8,6.8,'old',rot=T); b(12.4,4.6,-2.4,.6,4.8,4.8,'glass',rot=T)
new('scouts_whistle')
stand(11); disc(9,6,-3,6,'gold',x=3); disc(9,4,3,.6,'old',x=3); disc(9,2,3.6,.6,'gold',x=3,step=1); b(-9,10.6,-2.6,10,4.2,5.2,'gold'); b(-2.6,14.8,-1.8,2.6,.4,3.6,'black'); b(-10.2,10.2,-3,1.2,5,6,'old')
b(8.6,12,-.8,1.2,3.4,1.6,'gold'); b(8.6,15.4,-.7,3,1.2,1.4,'iron')
for i,(x,y) in enumerate(((10.4,13),(10.8,10.6),(10.4,8.2),(10.8,5.8),(10.4,3.4),(10.6,1))): b(x-.6,y,-.6,1.3,2.2,1.3,'paper' if i%2 else 'old')
new('shield_breaker')
c(0,14,1,8,'dark'); b(-9,1,-3.6,7,8,2,'silver',rot=('z',22.5,(-5,1,-3))); b(-1,1,-3.8,7,5,2,'iron',rot=('z',-22.5,(3,1,-3))); T=('z',-22.5,(-3,1,1)); b(-4,1,0,2.4,15,2.4,'wood',rot=T); b(-8,15,-1.4,11,6,5.4,'iron',rot=T); b(3,14.6,-1.8,1.6,6.8,6.2,'silver',rot=T); b(-9.6,14.6,-1.8,1.6,6.8,6.2,'silver',rot=T)
new('smoldering_torch')
stand(8); c(2,3,11,3,'wood'); c(4,3.4,1.4,3.4,'dark'); c(9,3.4,1.4,3.4,'dark'); c(12.4,5,2.4,5,'iron'); c(14.8,7,1,7,'orange'); c(15.8,8,3.4,8,'flame'); c(19.2,6,1.8,6,'orange'); c(21,3,1.6,3,'flame'); c(22.6,1.4,1,1.4,'flame'); b(-2,15.8,4,4,2.4,.4,'glowy')
new('snare_wire')
stand(9)
for r,m,z in((10,'iron',0),(8,'silver',.6),(6,'iron',1.2),(4,'silver',1.8),(2,'copper',2.4)): disc(12,r,-1.4 if r==10 else z-.2,2.0 if r==10 else .8,m,step=1 if r<4 else 2)
b(7,4,1,1,5,1,'silver',rot=('z',45,(7,6,1))); c(1,3,2,3,'iron',x=10.6,z=1.6); c(3,1.4,2,1.4,'silver',x=10.6,z=1.6)
new('spring_flask')
c(0,8,1,8,'glass'); c(1,12,2,11,'glass'); c(3,15,5,13,'aqua'); c(8,15,3,13,'glass'); c(11,12,2,11,'glass'); c(13,8,1,8,'glass'); c(14,4.6,3,4.6,'glass'); c(17,6,3,6,'green'); b(-5.4,8.4,6.5,3,2,.4,'glowy'); b(2,4,6.5,1.4,1.4,.4,'glowy'); b(4.4,6,6.5,1,1,.4,'glowy')
new('storm_coil')
c(0,14,4,11,'silver'); c(4,12,1,9,'iron'); c(5,4,11,4,'iron')
for y in(6,8.6,11.2,13.8): c(y,10,1.6,9,'copper')
ball(15.8,7,'silver')
for i,(x,w) in enumerate(((2,3),(1.4,3),(.6,3),(-.4,3.4),(-1.2,3.6),(-1.4,6.4),(-.8,5.6),(.6,3),(0,2.8),(-.6,2.6),(-1.2,2.2),(-1.6,1.6),(-2,1.2))): b(x-.6,19-i*1.2,4.8,w,1.2,1.5,'bolt')
new('tarnished_crown')
c(0,19,3,14,'old'); 
for z in(-6.6,5.2): 
    b(-9,3,z,18,5,1.4,'old')
    for x in(-9,-1.8,5.4): b(x,8,z,3.6,3,1.4,'old'); b(x+.8,11,z,2,2.4,1.4,'old')
    for x in(-7.2,0,7.2): c(13.4 if x else 13.4,2.6,2.6,2.6,'gold',x=x,z=z+.7)
for x in(-9,7.6): b(x,3,-5.2,1.4,5,10.4,'old'); b(x,8,-1.8,1.4,3,3.6,'old'); c(11,2.4,2.4,2.4,'gold',x=x+.7)
for x,m in((-6,'blue'),(0,'black'),(6,'blue')): disc(5.4,2,6.6,.8,m,x=x,step=1)
new('thiefs_gloves')
c(0,12,4,7,'dark',x=-1); c(1.4,12.4,1.2,7.4,'gold',x=-1); c(4,12,8,5,'leather',x=-1)
for i,h in enumerate((6,8,7,5)): c(12,2.6,h,3.6,'leather',x=-5.6+i*3.05)
b(-9.6,6,-1.6,3,6,3.2,'leather',rot=('z',22.5,(-7,6,0))); disc(5,5,3.6,1.6,'gold',x=6); disc(5,3,5.2,.5,'old',x=6)
new('tide_charm')
stand(8); 
for i in range(-3,4): h=(17,15.6,13.4,10.4)[abs(i)]; b(i*2.6-1.3,4+abs(i)*.9,-1.2-abs(i)*.3,2.62,h,2.6+(.7 if i%2==0 else 0),'shell')
c(3,8,2,3.4,'shell'); ball(2,4.6,'glowy',z=2.6); c(20.6,1.2,2.4,1.2,'leather')
new('titans_bane')
stand(8); c(2,2,12,2,'wood'); c(12,4,4,3.4,'gold'); c(16,5.6,2,1.8,'silver'); c(18,4,2.6,1.6,'silver'); c(20.6,2.4,2,1.4,'mist'); c(22.6,1,1.2,1,'mist'); b(-.4,16,.9,.8,5,.3,'iron'); b(1.6,8,-1,3,5,2,'crimson',rot=('z',22.5,(1.6,13,0))); b(-4.4,9,-1,2.6,4,2,'red',rot=('z',-22.5,(-1.8,13,0)))
new('traders_pouch')
c(0,11,2,9,'sack',x=-3); c(2,14,8,12,'sack',x=-3); c(10,11,3,10,'sack',x=-3); c(13,8,1.6,7,'red',x=-3); c(14.6,10,2,9,'sack',x=-3); c(16.6,12,1.4,10,'sack',x=-3)
for i in range(6): c(i*1.6,5,1.3,5,'gold',x=6.8+(.4 if i%2 else 0),z=2.4); c(i*1.6+1.3,4.4,.3,4.4,'old',x=6.8,z=2.4)
new('trailblazers_map')
c(0,16,1.4,6,'dark')
ART=["nn         rr r","nnn  bbb    r r","nn   bbbb  r r ","      bb       ","  r            ","    r  r       ","         r     ","  nnn     r r  ","  nnnn     r   ","   nn     r r  "]
for i in range(3): b(-9+i*6,1.4,-1.2+(i%2)*.9,6.02,17+(i%2),1.2,'paper',art=[r[i*5:i*5+5] for r in ART])
new('training_weights')
b(-7,5,-1.5,14,3,3,'wood')
for q in(-1,1): b(q*7-1.4,0,-6,2.8,13,12,'silver'); b(q*9.4-1,1.5,-4.5,2,10,9,'iron'); b(q*4.9-.7,2.4,-4,1.4,8.4,8,'iron')
new('vampiric_fang')
stand(8); c(2,2,3,2.4,'bone'); c(5,4,4,4,'bone'); c(9,6,4,5.4,'bone'); c(13,8,4,7,'bone'); c(17,10,3,8.4,'crimson'); c(20,8,1,6.6,'gold'); b(-.5,8,2.7,1,9,.9,'paper')
c(2,3,1,3,'red',x=5.4,z=2); c(3,4.4,3,4.4,'red',x=5.4,z=2); c(6,3,2,3,'red',x=5.4,z=2); c(8,1.4,1.6,1.4,'red',x=5.4,z=2)
new('verdant_seed')
c(0,9,1,8,'leather'); c(1,13,2,12,'leather'); c(3,15,6,13,'leather'); c(9,12,2,11,'leather'); c(11,7,1,7,'leather'); b(-.6,1.6,6.5,1.2,8,.4,'dark'); c(12,2,5,2,'green')
for q in(-1,1): b(min(0,q*6),15.6,-1.4,6,1.6,2.8,'green',rot=('z',q*22.5,(0,16,0))); b(q*7.4-2.8,18,-2.2,5.6,3,4.4,'green',rot=('z',q*22.5,(q*6,18,0))); b(q*10.4-1,20.6 if False else 20,-1,2,2.4,2,'leaf')
new('vile_thorn')
stand(8); T=('z',-22.5,(-3,2,0)); b(-4.2,1.6,-1.2,2.4,18,2.4,'lilac',rot=T); x0=-3+math.sin(math.radians(22.5))*18; ball(17,6,'pink',x=x0+1)
for y,s in((5,1),(8,-1),(11,1),(14,-1)): X=-3+(y-2)*.414; b(X+(0.6 if s>0 else -3.6),y,-.5,3,1.1,1,'violet',rot=('z',s*22.5,(X,y,0)))
c(2,3,1,3,'green',x=6.6,z=1.6); c(3,5,3,5,'green',x=6.6,z=1.6); c(6,3.4,2,3.4,'green',x=6.6,z=1.6); c(8,1.6,2,1.6,'green',x=6.6,z=1.6)
new('wardens_seal')
stand(9); disc(11,9,-2,4,'red'); disc(11,7,2,.7,'crimson'); disc(11,6,2.7,.4,'red'); disc(11,4,3.1,.5,'crimson'); disc(11,2,3.6,.6,'red',step=1); c(20,4,2,3,'wood'); c(22,6,2,4.4,'wood')

def paint(w,h,m,f,r,art):
    im=Image.new('RGB',(w,h)); base=2.2+{'up':.6,'down':-.8,'east':-.2,'west':-.2}.get(f,0)+(.6 if m in('mist','glow') else 0)
    for y in range(h):
        for x in range(w):
            v=base+r.uniform(-.38,.38)
            if m in('wood','dark'): v+=(-.7 if (x if h>=w else y)%3==2 else .15)
            if m in CLOTH and h>5: v+=.5-1.0*y/h
            if min(w,h)>3: v+=(.7 if y==0 or x==0 else 0)-(.7 if y==h-1 or x==w-1 else 0)
            im.putpixel((x,y),PAL[m][max(0,min(4,round(v)))])
    if art and f=='south':
        for y,l in enumerate(art):
            for x,k in enumerate(l,(w-len(art[0]))//2):
                if k!=' ' and 0<=x<w and y+(h-len(art))//2<h: im.putpixel((x,y+(h-len(art))//2),INK[k])
    return im

ROOT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/cobbletowers"
SUPPLIES = ("full_heal", "max_potion", "mystery_bag")
TONES = {"common": "8d95a8", "uncommon": "62d06a", "rare": "b07cff", "supply": "7fb6ec"}
SIDES = {"east": (0, 1), "west": (0, -1), "up": (1, 1), "down": (1, -1), "south": (2, 1), "north": (2, -1)}
BACK = {"east": "west", "west": "east", "up": "down", "down": "up", "south": "north", "north": "south"}
RIM = .65


def pose(e):
    if not e["rot"]: return np.eye(3), np.zeros(3)
    ax, deg, o = e["rot"]; t = math.radians(deg); k, l = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[ax]
    m = np.eye(3); m[k, k] = m[l, l] = math.cos(t); m[k, l] = -math.sin(t); m[l, k] = math.sin(t)
    o = np.array(o, float); return m, o - m @ o


def corners(lo, up, ax, sg):
    """the four corners of a side, anticlockwise from outside"""
    j, k = (ax + 1) % 3, (ax + 2) % 3; out = []
    for p, q in ((0, 0), (1, 0), (1, 1), (0, 1)):
        v = list(lo); v[ax] = up[ax] if sg > 0 else lo[ax]; v[j] = up[j] if p else lo[j]; v[k] = up[k] if q else lo[k]; out.append(v)
    return out if sg > 0 else out[::-1]


def outline(els):
    """The outline: the inner sides of every box made a little larger, but only where nothing of the model lies behind, seen from where customers stand."""
    P = [pose(e) for e in els]; A = np.array([e["a"] for e in els], float); B = np.array([e["b"] for e in els], float)
    looks = []
    for yaw in (-28, -14, 0, 14, 28):
        for down in (0, 14, 28):
            y, p = math.radians(yaw), math.radians(down); looks.append((math.sin(y) * math.cos(p), -math.sin(p), -math.cos(y) * math.cos(p)))
    looks = np.array(looks); out = []
    for i, e in enumerate(els):
        M, T = P[i]; lo, up = A[i] - RIM, B[i] + RIM
        for name, (ax, sg) in SIDES.items():
            j, k = (ax + 1) % 3, (ax + 2) % 3; nj, nk = (max(1, round(up[a] - lo[a])) for a in (j, k))
            gj, gk = np.linspace(lo[j], up[j], nj + 1), np.linspace(lo[k], up[k], nk + 1)
            C = np.zeros((nj, nk, 3)); C[..., ax] = up[ax] if sg > 0 else lo[ax]; C[..., j] = ((gj[1:] + gj[:-1]) / 2)[:, None]; C[..., k] = ((gk[1:] + gk[:-1]) / 2)[None]
            W = C.reshape(-1, 3) @ M.T + T; n = M[:, ax] * sg; seen = looks @ n > .12
            keep = W[:, 1] > .1
            if not seen.any(): continue
            D = looks[seen]; hit = np.zeros((len(W), len(D)), bool)
            for q, (N, S) in enumerate(P):
                L = (W - S) @ N; d = D @ N
                if q != i: keep &= ~((L > A[q] - RIM + .01) & (L < B[q] + RIM - .01)).all(1)
                d = np.where(abs(d) < 1e-9, 1e-9, d); t0 = (A[q] - L)[:, None] / d; t1 = (B[q] - L)[:, None] / d
                near = np.minimum(t0, t1).max(2); far = np.maximum(t0, t1).min(2); hit |= (far > np.maximum(near, .02))
            keep = (keep & (hit.mean(1) < .4)).reshape(nj, nk)
            out.append((i, name, gj, gk, keep, up[ax] if sg > 0 else lo[ax]))
    return out


def rects(keep):
    left = keep.copy(); out = []
    for a in range(left.shape[0]):
        for c in range(left.shape[1]):
            if not left[a, c]: continue
            w = 1
            while c + w < left.shape[1] and left[a, c + w]: w += 1
            h = 1
            while a + h < left.shape[0] and left[a + h, c:c + w].all(): h += 1
            left[a:a + h, c:c + w] = False; out.append((a, a + h, c, c + w))
    return out


def side_uv(name, f):
    return {"south": (f[0], 1 - f[1]), "north": (1 - f[0], 1 - f[1]), "east": (1 - f[2], 1 - f[1]), "west": (f[2], 1 - f[1]), "up": (f[0], f[2]), "down": (f[0], 1 - f[2])}[name]


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True); path.write_text(text, encoding="utf8", newline="\n")


def glint(tone):
    """the outline's picture: its colour, with a light band that crosses it and then rests"""
    rgb = [int(TONES[tone][i:i + 2], 16) for i in (0, 2, 4)]; pale = [round(v + (255 - v) * .6) for v in rgb]; n = 28
    im = Image.new("RGB", (32, 32 * n), tuple(rgb))
    for f in range(1, n):
        for y in range(32):
            for x in range(32):
                if abs(x + (31 - y) * .6 - (2 + f * 1.75)) < 2.2: im.putpixel((x, f * 32 + y), tuple(pale))
    im.save(ROOT / f"textures/item/goods/rim_{tone}.png", optimize=True)
    write(ROOT / f"textures/item/goods/rim_{tone}.png.mcmeta", json.dumps({"animation": {"frametime": 1, "frames": [{"index": 0, "time": 56}] + list(range(1, n))}}))


def main():
    page, sheets, most = {}, {}, (0, "")
    (ROOT / "textures/item/goods").mkdir(parents=True, exist_ok=True)
    for tone in TONES: glint(tone)
    for n, els in sorted(models.items()):
        r = random.Random(n); todo = []
        for e in els:
            s = [q - p for p, q in zip(e["a"], e["b"])]; e["at"] = {}
            for f in ("north", "south", "east", "west", "up", "down"):
                w, h = {"n": (s[0], s[1]), "s": (s[0], s[1]), "e": (s[2], s[1]), "w": (s[2], s[1])}.get(f[0], (s[0], s[2])); todo.append((max(1, round(w)), max(1, round(h)), e, f))
        S = 128; sheet = Image.new("RGBA", (S, S)); x = y = row = 0
        for w, h, e, f in sorted(todo, key=lambda t: (-t[1], -t[0])):
            if x + w > S: x, y, row = 0, y + row, 0
            assert y + h <= S, n
            sheet.paste(paint(w, h, e["m"], f, r, e["art"]), (x, y)); e["at"][f] = (x, y, x + w, y + h); x += w; row = max(row, h)
        H = next(v for v in (16, 32, 64, 128) if v >= y + row); sheet = sheet.crop((0, 0, S, H)); sheet.save(ROOT / f"textures/item/goods/{n}.png", optimize=True); sheets[n] = sheet
        to = lambda p: [round(8 + float(p[0]), 3), round(float(p[1]), 3), round(8 + float(p[2]), 3)]
        turn = lambda e: {"rotation": {"origin": to(e["rot"][2]), "axis": e["rot"][0], "angle": e["rot"][1]}} if e["rot"] else {}
        out, quads = [], []
        for e in els:
            out.append({"from": to(e["a"]), "to": to(e["b"]), **turn(e), "faces": {f: {"uv": [u[0] * 16 / S, u[1] * 16 / H, u[2] * 16 / S, u[3] * 16 / H], "texture": "#0"} for f, u in e["at"].items()}})
            M, T = pose(e); size = [q - p for p, q in zip(e["a"], e["b"])]
            for f, (ax, sg) in SIDES.items():
                u = e["at"][f]; q = []
                for v in corners(e["a"], e["b"], ax, sg):
                    a, c = side_uv(f, [(v[i] - e["a"][i]) / size[i] for i in range(3)]); w = M @ np.array(v, float) + T
                    q += [*(round(float(k), 3) for k in w), u[0] + (u[2] - u[0]) * a, u[1] + (u[3] - u[1]) * c]
                quads.append(q)
        write(ROOT / f"models/item/goods/{n}.json", json.dumps({"textures": {"0": f"cobbletowers:item/goods/{n}"}, "elements": out}, separators=(",", ":")))
        rim, edge = [], []
        for i, f, gj, gk, keep, plane in outline(els):
            ax, sg = SIDES[f]; j, k = (ax + 1) % 3, (ax + 2) % 3; M, T = pose(els[i])
            def flat(a0, a1, c0, c1):
                lo, up = [0] * 3, [0] * 3; lo[ax] = up[ax] = plane; lo[j], up[j], lo[k], up[k] = gj[a0], gj[a1], gk[c0], gk[c1]; return lo, up
            for q in rects(keep):
                lo, up = flat(*q); u0, u1 = (max(0, min(16, (v + 16) / 2)) for v in (lo[0], up[0])); v0, v1 = (max(0, min(16, (32 - v) / 2)) for v in (up[1], lo[1]))
                if u1 - u0 < .1: u0, u1 = max(0, u0 - .1), min(16, u0 + .1)
                if v1 - v0 < .1: v0, v1 = max(0, v0 - .1), min(16, v0 + .1)
                g = BACK[f]; uv = [u1, v0, u0, v1] if g == "north" else [u0, v0, u1, v1]
                rim.append({"from": to(lo), "to": to(up), **turn(els[i]), "faces": {g: {"uv": [round(v, 3) for v in uv], "texture": "#rim"}}})
            for a in range(0, keep.shape[0]):
                for c0, c1 in runs(keep[a]):
                    lo, up = flat(a, a + 1, c0, c1); q = [M @ np.array(v, float) + T for v in corners(lo, up, ax, sg)[::-1]]
                    edge.append([round(float(v), 2) for p in q for v in p])
        write(ROOT / f"models/item/goods/rim/{n}.json", json.dumps({"elements": rim}, separators=(",", ":")))
        for tone in (("supply",) if n in SUPPLIES else ("common", "uncommon", "rare")):
            write(ROOT / f"models/item/goods/rim/{n}_{tone}.json", json.dumps({"parent": f"cobbletowers:item/goods/rim/{n}", "textures": {"rim": f"cobbletowers:item/goods/rim_{tone}"}}))
        most = max(most, (len(rim), n)); page[n] = (quads, edge)
    print(len(models), "goods; most outline pieces", most, "; page faces at most", max(len(q) + len(r) for q, r in page.values()))
    if len(sys.argv) > 1:
        W, y, at = 512, 0, {}
        for i, (n, sh) in enumerate(sorted(sheets.items(), key=lambda t: -t[1].height)):
            if i % 4 == 0: y0 = y; y += sh.height
            at[n] = (i % 4 * 128, y0)
        H = next(v for v in (256, 512, 1024) if v >= y); atlas = Image.new("RGBA", (W, H)); res = {}
        for n, (ox, oy) in at.items():
            atlas.paste(sheets[n], (ox, oy)); f = []
            for q in page[n][0]:
                for v in range(0, 20, 5): f += [*q[v:v + 3], round((q[v + 3] + ox) / W, 6), round((q[v + 4] + oy) / H, 6)]
            res[n] = {"faces": f, "rim": [v for q in page[n][1] for v in q]}
        to = Path(sys.argv[1]); atlas.save(to / "textures/towers/goods.png", optimize=True)
        (to / "towers/goods.json.gz").write_bytes(gzip.compress(json.dumps(res, separators=(",", ":")).encode(), 9, mtime=0)); print("page atlas", W, H, (to / "towers/goods.json.gz").stat().st_size // 1024, "KB")


def runs(row, most=3):
    """stretches of an edge no longer than a few pixels, so the light can cross it in steps"""
    c = 0
    while c < len(row):
        if not row[c]: c += 1; continue
        e = c
        while e < len(row) and row[e] and e - c < most: e += 1
        yield c, e
        c = e


if __name__ == "__main__":
    main()
