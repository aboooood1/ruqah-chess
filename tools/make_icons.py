from PIL import Image, ImageDraw, ImageFilter
import math, os

S=2048; U=S/1000.0
def P(pts): return [(x*U,y*U) for x,y in pts]

def smooth(pts, closed=True, samples=14):
    # Catmull-Rom
    pts=list(pts); n=len(pts); out=[]
    rng=range(n) if closed else range(n-1)
    for i in rng:
        p0=pts[(i-1)%n] if closed else pts[max(i-1,0)]
        p1=pts[i]; p2=pts[(i+1)%n] if closed else pts[i+1]
        p3=pts[(i+2)%n] if closed else pts[min(i+2,n-1)]
        for j in range(samples):
            t=j/samples; t2=t*t; t3=t2*t
            out.append(tuple(0.5*((2*p1[k])+(-p0[k]+p2[k])*t+(2*p0[k]-5*p1[k]+4*p2[k]-p3[k])*t2+(-p0[k]+3*p1[k]-3*p2[k]+p3[k])*t3) for k in (0,1)))
    return out

def gradient(size, top, bottom):
    g=Image.new('RGB',(1,size))
    for y in range(size):
        t=y/(size-1)
        g.putpixel((0,y),tuple(int(top[i]+(bottom[i]-top[i])*t) for i in range(3)))
    return g.resize((size,size))

def gold_fill(mask, top=(250,224,150), mid=(222,172,78), bot=(168,116,34)):
    g=Image.new('RGB',(1,S))
    for y in range(S):
        t=y/(S-1)
        c = tuple(int(top[i]+(mid[i]-top[i])*(t*2)) for i in range(3)) if t<.5 else tuple(int(mid[i]+(bot[i]-mid[i])*((t-.5)*2)) for i in range(3))
        g.putpixel((0,y),c)
    g=g.resize((S,S)).convert('RGBA'); g.putalpha(mask); return g

def piece_layer(shapes):
    """shapes: list of point-lists (1000-space). Returns RGBA gold piece with outline+shading hooks via mask."""
    mask=Image.new('L',(S,S),0); d=ImageDraw.Draw(mask)
    for sh in shapes: d.polygon(P(sh),fill=255)
    layer=gold_fill(mask)
    # left light sheen
    sheen=Image.new('RGBA',(S,S),(0,0,0,0)); sd=ImageDraw.Draw(sheen)
    sd.polygon(P([(180,120),(470,120),(300,880),(60,880)]),fill=(255,255,230,42))
    sheen.putalpha(Image.composite(sheen.split()[3],Image.new('L',(S,S),0),mask))
    layer=Image.alpha_composite(layer,sheen)
    # outline: erode-ish via edge = mask - shrunk mask (blur+threshold trick)
    shrunk=mask.filter(ImageFilter.GaussianBlur(6*U)).point(lambda v:255 if v>200 else 0)
    edge=Image.new('L',(S,S),0)
    import numpy as np
    m=np.array(mask); s=np.array(shrunk)
    edge=Image.fromarray(((m>0)&(s==0)).astype('uint8')*255)
    out=Image.new('RGBA',(S,S),(92,60,14,255)); out.putalpha(edge)
    layer=Image.alpha_composite(layer,out)
    return layer

def build_pieces():
    img=Image.new('RGBA',(S,S),(0,0,0,0))
    # QUEEN (behind, right)
    crown=[(585,300),(600,205),(645,275),(680,180),(715,275),(760,205),(775,300),(760,345),(600,345)]
    collar=[(595,345),(765,345),(755,395),(605,395)]
    qbody=[(620,395),(740,395),(765,700),(595,700)]
    qbase=[(575,700),(785,700),(800,790),(560,790)]
    qplinth=[(550,790),(810,790),(810,835),(550,835)]
    img=Image.alpha_composite(img,piece_layer([smooth(crown,True,6),collar,qbody,qbase,qplinth]))
    d=ImageDraw.Draw(img); dark=(92,60,14,220)
    for x in (612,680,748): d.ellipse([ (x-17)*U,(168 if x==680 else 192)*U,(x+17)*U,(202 if x==680 else 226)*U],fill=(250,224,150,255),outline=dark,width=int(5*U))
    d.line(P([(605,370),(755,370)]),fill=dark,width=int(6*U))
    d.line(P([(585,745),(778,745)]),fill=dark,width=int(6*U))
    # shading stripe on queen body
    d.polygon(P([(700,400),(738,400),(762,700),(712,700)]),fill=(186,134,44,255))

    # KNIGHT (front, left, facing left)
    body=[(468,228),(434,186),(406,238),(345,292),(278,372),(242,432),(248,478),(322,476),(362,528),(338,618),(332,705),(545,705),(548,545),(528,380),(498,272)]
    kbase=[(300,705),(572,705),(592,790),(280,790)]
    kplinth=[(262,790),(610,790),(610,835),(262,835)]
    img=Image.alpha_composite(img,piece_layer([smooth(body,True,10),kbase,kplinth]))
    d=ImageDraw.Draw(img)
    # mane shading along back
    mane=smooth([(498,272),(528,380),(548,545),(545,705),(492,705),(492,500),(472,360),(455,285)],True,10)
    d.polygon(P(mane),fill=(193,142,50,255))
    d.line(P(smooth([(478,280),(505,400),(518,560),(515,700)],False,10)),fill=dark,width=int(6*U))
    # face details
    d.ellipse([372*U,318*U,402*U,348*U],fill=(70,45,10,255))          # eye
    d.ellipse([268*U,428*U,290*U,448*U],fill=(70,45,10,200))          # nostril
    d.line(P([(252,462),(322,458)]),fill=dark,width=int(6*U))          # mouth
    d.line(P(smooth([(420,240),(360,320),(300,410)],False,10)),fill=(246,222,158,255),width=int(7*U))  # forehead light
    d.line(P([(292,748),(582,748)]),fill=dark,width=int(6*U))          # base groove
    d.line(P([(262,812),(610,812)]),fill=dark,width=int(5*U))
    d.line(P([(550,812),(810,812)]),fill=dark,width=int(5*U))
    return img

def background():
    bg=gradient(S,(24,128,99),(9,74,58)).convert('RGBA')  # around #146C54
    # enforce center approx #146C54 via overlay tint
    ov=Image.new('RGBA',(S,S),(20,108,84,90)); bg=Image.alpha_composite(bg,ov)
    ov2=Image.new('RGBA',(S,S),(0,0,0,0)); d=ImageDraw.Draw(ov2)
    cell=S//8
    for r in range(8):
        for c in range(8):
            if (r+c)%2==0: d.rectangle([c*cell,r*cell,(c+1)*cell,(r+1)*cell],fill=(255,255,255,16))
    bg=Image.alpha_composite(bg,ov2)
    # vignette
    vig=Image.new('L',(S,S),0); vd=ImageDraw.Draw(vig)
    vd.ellipse([-S*0.25,-S*0.25,S*1.25,S*1.25],fill=255)
    vig=vig.filter(ImageFilter.GaussianBlur(S*0.18))
    dark=Image.new('RGBA',(S,S),(0,30,22,110))
    bg=Image.composite(bg,Image.alpha_composite(bg,dark),vig)
    return bg

pieces=build_pieces()   # occupies x~240-810, y~165-835 in 1000-space
# normalize pieces: crop bbox, scale to fit target fraction of canvas, center
bbox=pieces.getbbox(); crop=pieces.crop(bbox)
def place(canvas, frac, cy=0.5):
    tw=int(S*frac); th=int(crop.height*tw/crop.width)
    p=crop.resize((tw,th),Image.LANCZOS)
    # soft shadow
    sh=Image.new('RGBA',(S,S),(0,0,0,0))
    sil=Image.new('RGBA',p.size,(0,25,18,140)); sil.putalpha(p.split()[3].point(lambda v:int(v*0.55)))
    sh.alpha_composite(sil,((S-tw)//2,int(S*cy-th/2)+int(14*U)))
    sh=sh.filter(ImageFilter.GaussianBlur(12*U))
    canvas=Image.alpha_composite(canvas,sh)
    canvas.alpha_composite(p,((S-tw)//2,int(S*cy-th/2)))
    return canvas

master=place(background(),0.72)                      # launcher square full-bleed
round_img=Image.new('RGBA',(S,S),(0,0,0,0))
cmask=Image.new('L',(S,S),0); ImageDraw.Draw(cmask).ellipse([0,0,S,S],fill=255)
round_img.paste(master,(0,0),cmask)
fg=place(Image.new('RGBA',(S,S),(0,0,0,0)),0.60)    # adaptive foreground, safe zone
# logo: rounded-square on transparent
logo=Image.new('RGBA',(S,S),(0,0,0,0))
rmask=Image.new('L',(S,S),0); ImageDraw.Draw(rmask).rounded_rectangle([0,0,S,S],radius=int(S*0.22),fill=255)
logo.paste(master,(0,0),rmask)
d=ImageDraw.Draw(logo); d.rounded_rectangle([6*U,6*U,S-6*U,S-6*U],radius=int(S*0.22),outline=(232,196,110,160),width=int(5*U))

res=os.path.expanduser('~/workspace/ruqah-chess/app/src/main/res')
dens={'mdpi':(48,108),'hdpi':(72,162),'xhdpi':(96,216),'xxhdpi':(144,324),'xxxhdpi':(192,432)}
for name,(ls,fs) in dens.items():
    folder=os.path.join(res,f'mipmap-{name}'); os.makedirs(folder,exist_ok=True)
    master.resize((ls,ls),Image.LANCZOS).save(os.path.join(folder,'ic_launcher.png'))
    round_img.resize((ls,ls),Image.LANCZOS).save(os.path.join(folder,'ic_launcher_round.png'))
    fg.resize((fs,fs),Image.LANCZOS).save(os.path.join(folder,'ic_launcher_foreground.png'))
os.makedirs(os.path.join(res,'drawable-nodpi'),exist_ok=True)
logo.resize((512,512),Image.LANCZOS).save(os.path.join(res,'drawable-nodpi','ic_ruqah_logo.png'))
master.resize((512,512),Image.LANCZOS).save('/tmp/ruqah_master.png')
fg.resize((432,432),Image.LANCZOS).save('/tmp/ruqah_fg.png')
print('done')
