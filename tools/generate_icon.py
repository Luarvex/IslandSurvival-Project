# Generates the launcher icon (app/src/main/res/drawable/ic_launcher_*.xml) and a round preview.
# Run from an empty folder: python3 tools/generate_icon.py, then copy fg.xml / bg.xml over the drawables.
import sys
from PIL import Image, ImageDraw
N=22; CELL=3; OFF=21
pal={'G':'#62C150','g':'#3F9A3C','h':'#8BDB6A','S':'#F2D27A','D':'#A0703F','d':'#74492A','T':'#8D5A2B','t':'#6A3F1E',
     'L':'#2F9445','l':'#71D263','R':'#E0503F','r':'#A83528','W':'#FFF1D6','w':'#E6CFA6','K':'#5D3A1A','B':'#7EC8F0','Y':'#FFD45C','y':'#FFF3B0','O':'#FF9F43'}
g=[['.']*N for _ in range(N)]
def put(x,y,c):
    if 0<=x<N and 0<=y<N: g[y][x]=c
cy=15
def span(y):
    w=20-4*abs(y-cy)
    if w<=0: return None
    return 11-w//2, 11+w//2-1
# island top with a sand rim
for y in range(cy-4,cy+5):
    a,b=span(y)
    for x in range(a,b+1):
        edge = x<=a+1 or x>=b-1
        put(x,y,'S' if edge else ('h' if (x*3+y)%7==0 else 'G'))
# sides: three rows under the lower edges, darker on the left
for y in range(cy,cy+5):
    a,b=span(y)
    for x in range(a,b+1):
        for k in range(1,4):
            yy=y+k
            if g[yy][x] in 'SGh' if 0<=yy<N else False: continue
            if 0<=yy<N and g[yy][x]=='.': put(x,yy,'d' if x<=10 else 'D')
# hut on the right of the top
hx,hb=12,14
for y in range(hb-3,hb+1):
    for x in range(hx,hx+5): put(x,y,'W' if x<hx+4 else 'w')
put(hx+1,hb,'K'); put(hx+1,hb-1,'K'); put(hx+3,hb-2,'B')
for (a,y,b) in [(hx-1,hb-4,hx+5),(hx,hb-5,hx+4),(hx+1,hb-6,hx+3)]:
    for x in range(a,b+1): put(x,y,'R' if x<=(a+b)//2 else 'r')
# palm on the left
px=6
for y,x in [(14,px),(13,px),(12,px),(11,px+1),(10,px+1),(9,px+1)]:
    put(x,y,'T' if y%2 else 't')
cxp,cyp=px+1,8
for dx,dy,c in [(-1,0,'L'),(0,0,'l'),(1,0,'L'),(-2,0,'l'),(2,0,'l'),(-3,1,'L'),(3,1,'L'),(-4,2,'L'),(4,2,'L'),
                (-1,-1,'L'),(0,-1,'l'),(1,-1,'L'),(-2,-1,'L'),(2,-1,'L'),(0,-2,'L'),(-3,0,'L'),(3,0,'L'),(0,1,'O'),(1,1,'O')]:
    put(cxp+dx,cyp+dy,c)
# hourglass sparkle (focus) top right
for x,y,c in [(17,3,'y'),(17,5,'y'),(16,4,'y'),(18,4,'y'),(17,4,'Y')]: put(x,y,c)
# write xml
paths={}
for y in range(N):
    for x in range(N):
        c=g[y][x]
        if c=='.': continue
        X=OFF+x*CELL; Y=OFF+y*CELL
        paths.setdefault(c,[]).append(f"M{X},{Y}h{CELL}v{CELL}h-{CELL}z")
fg=['<?xml version="1.0" encoding="utf-8"?>','<!-- Pixel-art island: grass top on an isometric block, palm, the hut, a focus sparkle. 22×22 cells of 3dp inside the 66dp safe zone. -->',
    '<vector xmlns:android="http://schemas.android.com/apk/res/android"','    android:width="108dp" android:height="108dp"','    android:viewportWidth="108" android:viewportHeight="108">']
for c,ps in paths.items():
    fg.append(f'    <path android:fillColor="{pal[c]}" android:pathData="{"".join(ps)}" />')
fg.append('</vector>')
open('fg.xml','w').write('\n'.join(fg)+'\n')
# background: dusk sky bands, sun, sea with foam
bands=['#1D3B6E','#28508A','#3A68A3','#5B7FB6','#8E8FBF','#D59AA6','#F2B58A']
bg=['<?xml version="1.0" encoding="utf-8"?>','<!-- Dusk sky in bands over a calm sea. -->','<vector xmlns:android="http://schemas.android.com/apk/res/android"','    android:width="108dp" android:height="108dp"','    android:viewportWidth="108" android:viewportHeight="108">']
h=60/len(bands)
for i,c in enumerate(bands):
    bg.append(f'    <path android:fillColor="{c}" android:pathData="M0,{i*h:.2f}h108v{h+0.5:.2f}h-108z" />')
bg.append('    <path android:fillColor="#FFE08A" android:pathData="M14,46h12v3h3v11h-18v-11h3z" />')
bg.append('    <path android:fillColor="#1E6FA8" android:pathData="M0,60h108v48h-108z" />')
bg.append('    <path android:fillColor="#2A86C2" android:pathData="M0,60h108v6h-108z" />')
bg.append('    <path android:fillColor="#F7D486" android:pathData="M11,62h18v2h-18zM15,66h10v2h-10z" />')
bg.append('    <path android:fillColor="#7FC4EA" android:pathData="M12,80h12v2h-12zM84,90h12v2h-12zM30,96h9v2h-9zM88,74h8v2h-8z" />')
bg.append('</vector>')
open('bg.xml','w').write('\n'.join(bg)+'\n')
# preview
S=8
img=Image.new('RGB',(108*S,108*S),'black'); d=ImageDraw.Draw(img)
for i,c in enumerate(bands): d.rectangle([0,i*h*S,108*S,(i+1)*h*S],fill=c)
d.polygon([(14*S,46*S),(26*S,46*S),(26*S,49*S),(29*S,49*S),(29*S,60*S),(11*S,60*S),(11*S,49*S),(14*S,49*S)],fill='#FFE08A')
d.rectangle([0,60*S,108*S,108*S],fill='#1E6FA8'); d.rectangle([0,60*S,108*S,66*S],fill='#2A86C2')
for (x,y,w) in [(11,62,18),(15,66,10)]: d.rectangle([x*S,y*S,(x+w)*S,(y+2)*S],fill='#F7D486')
for (x,y,w) in [(12,80,12),(84,90,12),(30,96,9),(88,74,8)]: d.rectangle([x*S,y*S,(x+w)*S,(y+2)*S],fill='#7FC4EA')
for y in range(N):
    for x in range(N):
        c=g[y][x]
        if c!='.': d.rectangle([(OFF+x*CELL)*S,(OFF+y*CELL)*S,(OFF+x*CELL+CELL)*S-1,(OFF+y*CELL+CELL)*S-1],fill=pal[c])
mask=Image.new('L',img.size,0); ImageDraw.Draw(mask).ellipse([0,0,108*S,108*S],fill=255)
out=Image.new('RGB',img.size,'white'); out.paste(img,(0,0),mask); out.save('preview.png')
print('\n'.join(''.join(r) for r in g))
