# Builds the style comparison PDF from the Roborazzi style shots.
from PIL import Image, ImageDraw, ImageFont
G='/home/user/rechnungs-app/build/guide-shots/'
F='/home/user/rechnungs-app/app/src/main/res/font/'
S=[('NORDLICHT_II','Nordlicht II','Der Standard von Kontor (Voreinstellung)'),
   ('KLARE_LINIE','Klare Linie','Wie ein Comic-Album: klare Linien, flache Farben'),
   ('NORDLICHT_NOIR','Nordlicht Noir','Schwarz und Gold, edel und ruhig'),
   ('DRIVE_IN','Drive-In','Amerikanisches Diner: Creme, Senfgelb, Asphalt'),
   ('SCHUTZRAUM','Schutzraum','50er-Jahre-Zukunft: Blau, Gelb und Stahl'),
   ('WERK_17','Werk 17','Werkstatt: Stahl, Signalorange, Warnstreifen'),
   ('ANSTOSS','Anstoß','Fußball unter Flutlicht: Navy, Cyan und Pokalgold'),
   ('NEON_NIGHTS','Neon Nights','Neonlicht bei Nacht: Violett, Pink und Cyan')]
W,H=3508,2480  # A4 landscape @300dpi
bold=lambda n: ImageFont.truetype(F+'dm_sans_bold.ttf',n)
reg=lambda n: ImageFont.truetype(F+'dm_sans_regular.ttf',n)
INK='#14213D'; MUTED='#5B6475'
def page(title,sub):
    p=Image.new('RGB',(W,H),'white'); d=ImageDraw.Draw(p)
    d.text((120,90),title,font=bold(96),fill=INK); d.text((120,215),sub,font=reg(48),fill=MUTED)
    d.text((W-120,H-80),'CHC-KON · Kontor-Stile im Vergleich · 17.12.2026 · Stand Code, Roborazzi-Aufnahmen',font=reg(32),fill=MUTED,anchor='rs')
    return p,d
def put(p,d,img,x,y,w,label=None):
    im=Image.open(img).convert('RGB'); h=round(im.height*w/im.width); im=im.resize((w,h),Image.LANCZOS)
    d.rounded_rectangle((x-4,y-4,x+w+4,y+h+4),radius=18,outline='#C9CED8',width=4); p.paste(im,(x,y))
    if label: d.text((x+w//2,y+h+22),label,font=reg(36),fill=MUTED,anchor='ma')
    return h
pages=[]
# overview: start screen, light + dark, 8 styles in two rows of four pairs
p,d=page('Kontor – 8 Stile im Vergleich','Startseite, hell und dunkel. Nordlicht II ist die Voreinstellung; die anderen sieben wählt man unter Betrieb › Einstellungen › Darstellung.')
pw=330; gap=30; cw=2*pw+gap; colgap=(W-240-4*cw)//3
for i,(sid,name,_) in enumerate(S):
    r,c=divmod(i,4); x=120+c*(cw+colgap); y=320+r*1040
    d.text((x,y),name,font=bold(48),fill=INK)
    put(p,d,G+f'STYLE_{sid}_hell_phone_01_start.png',x,y+80,pw)
    put(p,d,G+f'STYLE_{sid}_dunkel_phone_01_start.png',x+pw+gap,y+80,pw)
pages.append(p)
# one page per style: phones light/dark (3 screens each) + tablet start light/dark
for sid,name,desc in S:
    p,d=page(name,desc)
    pw=360; x0=120; y0=320
    for row,(md,lab) in enumerate((('hell','Hell'),('dunkel','Dunkel'))):
        y=y0+row*1040
        d.text((x0,y),lab,font=bold(44),fill=INK)
        for j,(n,l) in enumerate((('01_start','Start'),('02_rechnungen','Rechnungen'),('03_neue_rechnung','Neue Rechnung'))):
            put(p,d,G+f'STYLE_{sid}_{md}_phone_{n}.png',x0+j*(pw+50),y+70,pw,l)
        put(p,d,G+f'STYLE_{sid}_{md}_tablet_01_start.png',W-120-1300,y+70,1300,'Tablet – Start')
    pages.append(p)
out='/home/user/rechnungs-app/brand/styles/CHC-KON-App-Stile-Vergleich-261217-v1.pdf'
pages[0].save(out,save_all=True,append_images=pages[1:],resolution=300,quality=88)

print(out)
