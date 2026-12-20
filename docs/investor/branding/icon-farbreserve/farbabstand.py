import math, json
def srgb2lin(c):
    c/=255; return c/12.92 if c<=0.04045 else ((c+0.055)/1.055)**2.4
def hex2rgb(h): return [int(h[i:i+2],16) for i in (0,2,4)]
def lum(h): r,g,b=[srgb2lin(x) for x in hex2rgb(h)]; return 0.2126*r+0.7152*g+0.0722*b
def contrast(a,b):
    la,lb=sorted([lum(a),lum(b)],reverse=True); return (la+0.05)/(lb+0.05)
def lab(h):
    r,g,b=[srgb2lin(x) for x in hex2rgb(h)]
    X=(0.4124*r+0.3576*g+0.1805*b)/0.95047; Y=0.2126*r+0.7152*g+0.0722*b; Z=(0.0193*r+0.1192*g+0.9505*b)/1.08883
    f=lambda t: t**(1/3) if t>0.008856 else 7.787*t+16/116
    return 116*f(Y)-16, 500*(f(X)-f(Y)), 200*(f(Y)-f(Z))
def de2000(h1,h2):
    L1,a1,b1=lab(h1);L2,a2,b2=lab(h2)
    C1=math.hypot(a1,b1);C2=math.hypot(a2,b2);Cb=(C1+C2)/2
    G=0.5*(1-math.sqrt(Cb**7/(Cb**7+25**7)))
    a1p,a2p=a1*(1+G),a2*(1+G);C1p,C2p=math.hypot(a1p,b1),math.hypot(a2p,b2)
    h1p=math.degrees(math.atan2(b1,a1p))%360;h2p=math.degrees(math.atan2(b2,a2p))%360
    dL=L2-L1;dC=C2p-C1p
    dh=h2p-h1p
    if C1p*C2p==0: dh=0
    elif dh>180: dh-=360
    elif dh<-180: dh+=360
    dH=2*math.sqrt(C1p*C2p)*math.sin(math.radians(dh/2))
    Lb=(L1+L2)/2;Cbp=(C1p+C2p)/2
    hb=(h1p+h2p)/2
    if C1p*C2p!=0 and abs(h1p-h2p)>180: hb+=180
    T=1-0.17*math.cos(math.radians(hb-30))+0.24*math.cos(math.radians(2*hb))+0.32*math.cos(math.radians(3*hb+6))-0.20*math.cos(math.radians(4*hb-63))
    SL=1+0.015*(Lb-50)**2/math.sqrt(20+(Lb-50)**2);SC=1+0.045*Cbp;SH=1+0.015*Cbp*T
    dth=30*math.exp(-((hb-275)/25)**2);RC=2*math.sqrt(Cbp**7/(Cbp**7+25**7));RT=-math.sin(math.radians(2*dth))*RC
    return math.sqrt((dL/SL)**2+(dC/SC)**2+(dH/SH)**2+RT*(dC/SC)*(dH/SH))
TAKEN={"Kontor":"E85A4A","Belege":"F59A4A","Scanner":"6FB8F0","Zeiten":"B6A7F2","Einkauf & Lager":"F2C94C","Termine":"E7849E"}
CAND=[("Minze","8FD6C0","Palette"),("Limette","A8DC6A","Palette"),("Violett","8A63E0",""),("Königsblau","4D7CF0",""),
("Petrol","2FB3A6",""),("Grasgrün","5BBE6E",""),("Gold","D9A520",""),("Weiß","F5F6F8",""),("Rosé","F28DB2","Palette"),
("Magenta","D65DC8",""),("Türkis","45D0E6",""),("Kupfer","C98250",""),("Eisblau","A9C8F0",""),("Signalrot","FF3B3B","")]
out=[]
for n,h,src in CAND:
    c=contrast(h,"101A33"); near=min(TAKEN.items(),key=lambda kv:de2000(h,kv[1])); d=de2000(h,near[1])
    others=[de2000(h,x[1]) for x in CAND if x[1]!=h]
    out.append(dict(name=n,hex=h,src=src,contrast=round(c,1),near=near[0],de=round(d,1)))
    print(f"{n:11} {h} contrast {c:4.1f}  nearest {near[0]:16} dE {d:5.1f}")
json.dump(out,open("cand.json","w"),ensure_ascii=False)
print("--- taken pairwise min:")
import itertools
print(min((round(de2000(a,b),1),x,y) for (x,a),(y,b) in itertools.combinations(TAKEN.items(),2)))
