exec(open('art/cases.py').read().split('for sign in')[0])
for o in list(s.objects):
 if o.type=='MESH':b.data.objects.remove(o,do_unlink=True)
s.render.resolution_x=720
s.render.resolution_y=320
s.cycles.samples=6
s.camera.location=(2,-12,2.1);aim(s.camera)
colors=[(1,.31,.022),(.03,.31,.77),(.034,.38,.21),(.74,.047,.016),(.34,.085,.64),(.71,.79,.91),(.94,.15,.37)]
dark=mat((.047,.057,.075),.65)
metal=mat((.095,.12,.165),.84)
tree=paint.node_tree
nodes=tree.nodes
wave=nodes.new("ShaderNodeTexWave")
wave.bands_direction='DIAGONAL'
ramp=nodes.new("ShaderNodeValToRGB")
ramp.color_ramp.interpolation='CONSTANT'
el=ramp.color_ramp.elements
el[0].color=(.02,.024,.035,1)
el[1].position=.9
el[1].color=(.81,.68,.46,1)
base=el.new(.14)
highlight=el.new(.7)
tree.links.new(wave.outputs[0],ramp.inputs[0])
tree.links.new(ramp.outputs[0],nodes.get("Principled BSDF").inputs['Base Color'])
for g in range(6):
  for o in list(s.objects):
   if o.type=='MESH':b.data.objects.remove(o,do_unlink=True)
  s.camera.data.ortho_scale=[7.55,10.55,8.95,9.85,9.4,10.7][g]
  off=[500,480,445,450,440,510][g]
  def shape(points,coated=False,t=dark):
   coords=[((x-off)/100,(215-z)/100) for x,z in zip(points[::2],points[1::2])]
   n=len(coords)
   depth=.22 if coated else .18
   ctr=-.12 if not coated else 0
   verts=[(x,ctr+y,z) for y in (-depth,depth) for x,z in coords]
   mesh=b.data.meshes.new("Token")
   mesh.from_pydata(verts,[],[list(reversed(range(n))),list(range(n,n*2))]+[(i,(i+1)%n,n+(i+1)%n,n+i) for i in range(n)])
   o=b.data.objects.new("Tile",mesh);s.collection.objects.link(o)
   o.data.materials.append(paint if coated else t)
   v=o.modifiers.new('round','BEVEL');v.width=.042;v.segments=3;v.harden_normals=True
   o.modifiers.new("normal","WEIGHTED_NORMAL")
  def rect(x,y,w,h,coat=False,t=dark):
   shape([x,y,x+w,y,x+w,y+h,x,y+h],coat,t)
  class Details:
   def rounded_rectangle(self,bb,*args,**kw):
    x,y,r,z=bb
    rect(x,z-10,r-x,10);rect(r-10,y,10,z-y)
   def line(self,pts,*args):
    x,y,r,z=pts
    obj((x+r-2*off)/200,-.31,(430-y-z)/200,.055,.04,(z-y)/100,ink,.01).rotation_euler.y=(x-r)/(z-y)
   def ellipse(self,bb,*args):
    x,y,r,z=bb
    obj((x-off)/100,-.28,(215-y)/100,.075,.09,.075,steel,.025)
  d=Details()
  if g==0:
   shape([295,173,435,173,375,354,228,354,285,204,244,186],True)
   rect(226,349,155,18)
   d.rounded_rectangle((380,160,528,242),23,outline=metal,width=11)
   rect(256,90,34,15)
   rect(709,90,26,15)
   rect(239,105,526,85,True)
   rect(523,179,230,24)
   for x in range(270,361,14):d.line((x,121,x-12,165),'black',7)
   rect(420,116,120,26)
   rect(297,222,68,95)
  else:
   long=g in [1,5]
   end=[0,890,710,810,775,920][g]
   rect(410,170,end-410,24,False,metal)
   rect(end-30,161,76,41)
   rect(end+20,163,8,39,False,metal)
   shape([316,207,380,207,343,331,269,331],True)
   d.rounded_rectangle((350,197,450,266),16,outline=metal,width=9)
   if g!=1:
    h=[0,0,136,121,151,60][g]
    shape([456,209,537,209,553,211+h//2,592,206+h,517,226+h,474,230+h//2],False,metal)
    for x in range(475,530,15):d.line((x,242,x+43,192+h),'#23282d',6)
   if g==2:
    rect(109,167,230,18)
    rect(108,170,21,105)
   else:
    shape([36,155,236,155,329,179,329,220,242,213,39,287],True)
    rect(28,152,24,139)
    shape([75,193,200,192,87,236])
   rect(271,142,277,90,True)
   rect(532,148,end-603,72,True)
   rect(302,131, end-378,12)
   for x in range(540,end-96,25):
    rect(x,163,15,13)
    rect(x,200,15,9)
   if g in [3,5]:
    rect(340,99,122,37)
    rect(277,74,270,38,False,metal)
    rect(253,65,72,55)
    shape([484,74,545,58,590,58,590,129,545,129,484,112],True)
    rect(578,55,18,77)
    rect(390,55,32,22)
   elif not long:
    rect(336,97,79,38)
    rect(end-101,110,15,38)
   rect(311,160,160,18)
   rect(352,162,41,24,False,metal)
   for x in [289,487,518]: d.ellipse((x,203,x+9,212),'#13161a','#afafb4')
  for j in range(5):
   obj((300+10*j-off)/100,-.252,.28,.036,.08,.23,ink,.009).rotation_euler.y=.25
  for i,c in enumerate(colors):
   base.color=(*c,1)
   highlight.color=(*(v*.32 for v in c),1)
   wave.inputs['Scale'].default_value=.7+.11*g
   wave.inputs['Distortion'].default_value=[1,6,12,3,0,2,8][i]
   wave.inputs['Detail Scale'].default_value=.5+g*.15
   wave.inputs['Phase Offset'].default_value=g*2
   s.render.filepath=os.path.abspath('app/src/main/res/drawable-nodpi/skin%d%d.png'%(i,g))
   b.ops.render.render(write_still=True)
