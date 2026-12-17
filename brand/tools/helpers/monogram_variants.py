import sys,re; sys.path.insert(0,'/home/user/rechnungs-app/brand/tools')
import marks
src=open('/home/user/rechnungs-app/brand/tools/marks.py').read()
h='<body style="margin:0;padding:8px;background:#ddd;display:flex;flex-wrap:wrap;gap:8px;font:12px sans-serif">'
for v in [(20,8,22,34),(20,8,16,28),(20,8.5,14,24),(19,9,18,40),(21,7.5,12,20),(20,8,18,20)]:
    marks.chc_seal_body.__globals__  # noop
    code=src.replace('rad, sw, d, gap = 20, 8, 22, 34','rad, sw, d, gap = %s, %s, %s, %s'%v)
    ns={'__file__':'/home/user/rechnungs-app/brand/tools/marks.py','__name__':'x'}; exec(compile(code,'m','exec'),ns)
    s=ns['chc_mark']()
    h+=f'<div style="background:#F6EEDC;padding:6px;text-align:center">{s.replace("<svg ","<svg style=width:200px;height:200px ",1)}<br>{v} {s.replace("<svg ","<svg style=width:32px;height:32px ",1)}</div>'
open(sys.argv[1],'w').write(h)
