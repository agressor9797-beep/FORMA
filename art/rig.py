"""Fit the MIT-licensed WebXR generic right hand to FORMA's inspection poses.
The left support hand is mirrored at export. Only the baked poses ship.
"""
import numpy as np, json
from pathlib import Path
src=Path('art/hand/right.glb')
glb=src.read_bytes()
size=int.from_bytes(glb[12:16],'little')
doc=json.loads(glb[20:20+size])
def read(k):
    attr=doc['accessors'][k]
    info=doc['bufferViews'][attr['bufferView']]
    return np.frombuffer(glb,dtype={5126:'<f4',5123:'<u2',5121:'u1'}[attr['componentType']],offset=28+size+info.get('byteOffset',0),count=info['byteLength']//{5126:4,5123:2,5121:1}[attr['componentType']]).reshape(attr['count'],-1)
v,n,uv,j,w,f,b=map(read,range(7))
f=f.reshape(-1,3)
v=v*1000
joints=np.linalg.inv(b.reshape(-1,4,4).transpose(0,2,1))[:,:3,3]*1000

# Bind-space coordinates are in millimetres. Weld UV splits when smoothing
# positions and normals, but keep the split texture coordinates for rendering.
def unit(x):
    return x/np.maximum(np.linalg.norm(x,axis=-1,keepdims=True),1e-8)

def frame(axis,up):
    x=unit(axis)
    z=unit(np.cross(x,up))
    return np.stack((x,np.cross(z,x),z),axis=1)

def surface(points,faces):
    a,b,c=points[faces].transpose(1,0,2)
    normal=np.zeros_like(points)
    for ids in faces.T:np.add.at(normal,ids,np.cross(b-a,c-a))
    return unit(normal)

def refine(points,tex,faces):
    edges=np.stack([faces,faces[:,[1,2,0]]],axis=2).reshape(-1,2)
    unique,idx=np.unique(np.sort(edges,axis=1),axis=0,return_inverse=True)
    mid=idx.reshape(-1,3)+len(points)
    a,b,c=faces.T
    i,j,k=mid.T
    return (np.vstack([points,points[unique].mean(axis=1)]),
            np.vstack([tex,tex[unique].mean(axis=1)]),
            np.vstack([np.column_stack(q) for q in [(a,i,k),(i,b,j),(k,j,c),(i,j,k)]]))

def glove(width,depth,mode,seam,angle):
    # The wrist, thumb, and four rays. Each ray runs from the metacarpal
    # to the distal phalanx. An open index finger is specific to sidearms
    # and rifles. The support hand closes around the long axis instead.
    side=mode=='right'
    support=mode=='support'
    d=depth*20
    r=width*20
    q=np.zeros_like(joints,dtype=float)
    q[0]=(49,4,-35) if support else (59,-13,4) if side else (64,-13,-5)
    q[1:5]=[(34,9,15),(21,34,d+16),(-2,54,d+16),(-22,59,d+13)] if side else [
        (39,17,5),(21,33,d+9),(-5,35,d+16),(-18,26,d+16)]
    if support:q[1:5]=[(45,23,8),(33,33,d+6),(16,44,d+11),(4,50,d+12)]
    for i in range(4):
        base=5+i*5
        row=[31,12,-6.5,-23][i] if side else [29,10,-7.8,-23][i]
        x=-r+[3,0,2,6][i]
        q[base:base+5]=[
            (41+[0,-3,1,5][i],row*.72-6,-d-[5,10,9,3][i]),
            (x+10,row,-d-[10,13,11,8][i]),
            (x-8,row+[1,2,0,-2][i],d+4),
            (x+[9,14,12,9][i],row,d+[11,13,13,12][i]),
            (x+[26,34,32,25][i],row+[-3,-2,0,2][i],d+[9,8,7,6][i])]
    if support:
        for i in range(4):
            q[7+5*i:10+5*i,0]-=[5,11,15]
            q[7+5*i:10+5*i,2]-=[6,3,4]
    if side:
        q[6:10]=[(-9,39,-d-12),(-43,71,-d-12),(-62,88,-d-10),(-75,96,-d-9)]
    if side and angle<0:
        q[1:5]=[(28,7,24),(12,25,d+19),(-14,28,d+18),(-27,29,d+15)]
        q[6:10]=[(-7,27,-d-12),(-44,28,-d-10),(-61,29,-d-11),(-73,33,-d-10)]
    target=np.zeros_like(v,dtype=float)
    for k in range(25):
        influence=(w*(j==k)).sum(axis=1)
        if not influence.any():continue
        ref=(0,0,-1) if k>=5 else (1,0,0)
        up=(0,1,0) if k>=5 else (0,0,-1)
        if k==0:
            src=np.array([0,-1,0])
            dst=np.array([-.65,-.19,.78] if support else [-1,.49,-.40])
        else:
            src=joints[k+1]-joints[k]
            dst=q[k+1]-q[k]
        srcFrame=frame(src,ref)
        dstFrame=frame(dst,up)
        s=np.clip(np.linalg.norm(dst)/np.linalg.norm(src),.79,1.53)
        target+=influence[:,None]*(q[k]+((v-joints[k])@srcFrame*[s,1.18,1.18])@dstFrame.T)
    if side:
        # Keep the heel close to the backstrap instead of flaring out.
        pad=np.clip((v[:,2]+2)/25,0,1)*np.clip((v[:,1]+21)/48,0,1)
        target[:,2]+=pad*14.
        target[:,0]-=pad*8
        web=np.clip((v[:,0]-5)/21,0,1)*np.clip((-v[:,2]+2)/25,0,1)*np.clip((v[:,1]+38)/27,0,1)
        target[:,1]-=web*10
    # Seat the open boundary inside the fitted cuff. Blend a band of
    # bind-space vertices, rather than covering the wrist with another solid.
    start,end,up=seam
    direction=unit(end-start)
    sideAxis=unit(np.cross(direction,up))
    vertical=np.cross(sideAxis,direction)
    t=np.clip((v[:,1:2]-11)/42,0,1)
    a=np.arctan2(-(v[:,0]-29)/26,(10-v[:,2])/34)[:,None]
    fit=(20*start+(v[:,1:2]-39)*direction+
         (32-6*t)*np.cos(a)*vertical+(22-5*t)*np.sin(a)*sideAxis)
    target=target*(1-t*t*(3-2*t))+fit*t*t*(3-2*t)
    # Interpolate the original thumb influences across new vertices.
    flex=(w*np.take([0.,.04,.49,1.,1.]+[0.]*20,j)).sum(axis=1)
    data=np.column_stack([target,v,flex])
    data,tex,faces=refine(data,uv,f)
    data,tex,faces=refine(data,tex,faces)
    _,keep,idx=np.unique(data[:,3:6].round(3),axis=0,return_index=True,return_inverse=True)
    idx=idx.ravel()
    tri=idx[faces]
    from scipy.sparse import coo_matrix
    i0=tri.ravel()
    i1=tri[:,[1,2,0]].ravel()
    adj=coo_matrix((np.ones(len(i0)),(i0,i1)),shape=(len(keep),)*2).tocsr()
    adj=adj+adj.T
    weights=adj.sum(axis=1).A
    points=data[keep,:3]
    for k in range(6):
        points+=.61*(adj@points/weights-points)
    normal=surface(points,tri)
    points+=normal*1.04
    normal=surface(points,tri)
    da,db=(points[idx[faces[:,i]]]-points[idx[faces[:,0]]] for i in (1,2))
    ua,ub=(tex[faces[:,i]]-tex[faces[:,0]] for i in (1,2))
    tangent=unit(da*ub[:,1,None]-db*ua[:,1,None])*np.sign(ua[:,0]*ub[:,1]-ub[:,0]*ua[:,1])[:,None]
    basis=np.zeros_like(data[:,:3])
    for ids in faces.T:np.add.at(basis,ids,tangent)
    return np.column_stack([points[idx]/20,normal[idx],tex,16+np.rint(255*data[:,6]),unit(basis)]),faces
