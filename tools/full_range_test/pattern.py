import sys
W,H=768,432
cell=W//6; rowh=H//2
dark=[46,36,26,16,11,6]; bright=[205,215,225,237,243,249]
Y=bytearray(W*H)
for y in range(H):
    row = 0 if y<rowh else 1
    bg = 0 if row==0 else 255
    vals = dark if row==0 else bright
    yy = y - row*rowh
    for x in range(W):
        c=x//cell; xx=x-c*cell
        inbar = 20<=xx<cell-20 and 56<=yy<rowh-24
        Y[y*W+x]= vals[c] if inbar else bg
UV=bytes([128])*(W*H//4)
frame=bytes(Y)+UV+UV
with open('pattern.yuv','wb') as f:
    for i in range(20): f.write(frame)
