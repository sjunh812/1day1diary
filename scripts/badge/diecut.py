import bpy,sys,numpy as np
A=sys.argv[sys.argv.index('--')+1:];SRC,OUT=A[0],A[1];R=int(A[2]) if len(A)>2 else 22
im=bpy.data.images.load(SRC);w,h=im.size
p=np.array(im.pixels[:],dtype=np.float32).reshape(h,w,4)
P=R+8;H,W=h+2*P,w+2*P
src=np.zeros((H,W,4),np.float32);src[P:P+h,P:P+w]=p
a=src[...,3]>0.5
# 원판 거리 팽창
ys,xs=np.mgrid[-R:R+1,-R:R+1];disk=(xs**2+ys**2)<=R*R
m=np.zeros_like(a)
for dy,dx in zip(ys[disk],xs[disk]):
    m|=np.roll(np.roll(a,dy,0),dx,1)
# 가장자리 부드럽게(2px 상자 흐림 두 번)
f=m.astype(np.float32)
for _ in range(2):
    f=(f+np.roll(f,1,0)+np.roll(f,-1,0)+np.roll(f,1,1)+np.roll(f,-1,1))/5
out=np.zeros_like(src);out[...,:3]=1.0;out[...,3]=f
sa=src[...,3:4];out[...,:3]=src[...,:3]*sa+out[...,:3]*(1-sa);out[...,3]=np.maximum(out[...,3],src[...,3])
o=bpy.data.images.new('o',W,H,alpha=True);o.pixels=out.ravel().tolist();o.filepath_raw=OUT;o.file_format='PNG';o.save()
print('ok',W,H)
