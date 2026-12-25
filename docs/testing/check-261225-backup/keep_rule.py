from datetime import datetime as D, timedelta as T
def stay(files, w, n=5, days=5, tol=T(0)):   # files: (time,name)
    rank=lambda f:(f==w, f[0]<=w[0]+tol, f[0])
    o=sorted(files,key=rank,reverse=True); keep=o[:n]; seen=[]
    for f in o:
        d=f[0].date()
        if d not in seen:
            seen.append(d)
            if len(seen)<=days and f not in keep: keep.append(f)
    return keep
def t(s): return D.strptime(s,'%Y-%m-%d %H:%M')
A=[(t(f'2026-12-{d} 21:00'),d) for d in(22,23,24)]+[(t(f'2026-12-25 1{i}:00'),f'25{i}') for i in range(5)]
print('several a day',len(stay(A,A[-1])))
B=[(t(f'2026-12-{d} 21:00'),d) for d in(11,12,15,16,25)]; print('gap',len(stay(B,B[-1])))
import random; r=random.Random(1); mx=mt=0
for _ in range(20000):
    fs=[(D(2026,12,25)-T(minutes=r.randint(0,20000)),i) for i in range(25)]; w=max(fs)
    mx=max(mx,len(stay(fs,w))); mt=max(mt,len(stay(fs,w,10)))
print('most on phone',mx,'most in folder',mt)
# clock was ahead: five of January, then a week of evenings
fs=[(t(f'2027-01-0{i} 21:00'),f'J{i}') for i in range(1,6)]
for d in range(24,31):
    w=(t(f'2026-12-{d} 21:00'),f'D{d}'); fs=stay(fs+[w],w); print(d,[x[1] for x in fs])
# two devices, one folder: B always five minutes later, both every evening
for tol in (T(0),T(days=1)):
    fs=[]; bad=0
    for d in range(1,29):
        for dev,m in (('A',0),('B',5)):
            pass
        b=(t(f'2026-12-{d:02d} 21:05'),f'B{d}'); a=(t(f'2026-12-{d:02d} 21:00'),f'A{d}')
        fs=stay(fs+[b],b,10,5,tol); fs=stay(fs+[a],a,10,5,tol)
        if b not in fs: bad+=1
    print('B wrote first, A dated 5 min earlier; tolerance',tol,'evenings on which B lost its new copy',bad,'files',len(fs),sorted(x[1] for x in fs))
