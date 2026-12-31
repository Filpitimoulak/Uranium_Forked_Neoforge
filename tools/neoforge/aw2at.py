import sys
out=["# Made from uranium.accesswidener for NeoForge (tools/neoforge/aw2at.py)."]
for l in open(sys.argv[1]):
    p=l.split('#')[0].split()
    if len(p)<3 or p[0]=='accessWidener': continue
    k,kind=p[0],p[1]; o=p[2].replace('/','.')
    mod={'accessible':'public','mutable':'public-f','extendable':'public-f'}[k]
    if kind=='class': out.append(f"{mod} {o}")
    elif kind=='field': out.append(f"{mod} {o} {p[3]}")
    elif kind=='method': out.append(f"{'protected-f' if k=='extendable' else mod} {o} {p[3]}{p[4]}")
open(sys.argv[2],'w').write('\n'.join(out)+'\n'); print(len(out)-1)
