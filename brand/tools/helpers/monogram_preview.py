import sys; sys.path.insert(0,'/home/user/rechnungs-app/brand/tools')
import marks
f=marks.all_files()
keys=[k for k in f if 'chc' in k]; print(keys)
def sv(k,w): return f[k].replace('<svg ',f'<svg style="width:{w}px;height:{w}px" ',1)
light=[k for k in keys if 'mark' in k and 'dark' not in k][0]
dark=[k for k in keys if 'mark' in k and 'dark' in k] or [light]
icon=[k for k in keys if 'icon' in k] or [light]
h='<body style="margin:0;padding:16px;background:#ddd;display:flex;gap:12px">'
h+=f'<div style="background:#F6EEDC;padding:12px">{sv(light,260)}</div><div style="background:#22282B;padding:12px">{sv(dark[0],260)}</div><div style="background:#F6EEDC;padding:12px">{sv(icon[0],64)}{sv(light,32)}{sv(light,48)}</div>'
open('/tmp/claude-0/s/007924624433/scratchpad/mono.html','w').write(h)
