# splits the encoder output into access units, keeps the last 15 frames, writes [size][frame]...
import sys,struct,re
kind,src,dst=sys.argv[1:4]; d=open(src,'rb').read(); out=[]
if kind=='av1':
    def leb(o):
        v=s=0
        while 1:
            b=d[o];o+=1;v|=(b&127)<<s;s+=7
            if b<128:return v,o
    o=0
    while o<len(d):
        st=o;t=d[o]>>3&15;n,p=leb(o+1+(d[o]>>2&1));o=p+n
        if t==2: out.append(b'')
        out[-1]+=d[st:o]
else:
    pos=[m.start() for m in re.finditer(b'\0\0\1',d)]; nals=[]
    for i,p in enumerate(pos):
        e=pos[i+1] if i+1<len(pos) else len(d)
        nals.append(b'\0\0\0\1'+d[p+3:e].rstrip(b'\0'))
    cur=b'';vcl=False
    for n in nals:
        if kind=='hevc': t=n[4]>>1&63;isv=t<32;first=isv and n[6]&128
        else: t=n[4]&31;isv=t in(1,5);first=isv and n[5]&128
        if vcl and (not isv or first): out.append(cur);cur=b'';vcl=False
        cur+=n;vcl|=isv
    out.append(cur)
print(kind,len(out)); out=out[-15:]
with open(dst,'wb') as f:
    for x in out:f.write(struct.pack('>I',len(x))+x)
print(dst,sum(map(len,out)),[len(x) for x in out])
