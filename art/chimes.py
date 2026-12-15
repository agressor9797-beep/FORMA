import random,wave,math,struct
random.seed(19)
sr=24000
for name,notes in [('unlock',[(0,155),(.11,310),(.2,465)]),('prize',[(0,523),(.08,659),(.16,784),(.26,1046)]),('rare',[(0,659),(.09,830),(.18,988),(.27,1318),(.38,1661)])]:
 with wave.open('app/src/main/res/raw/'+name+'.wav','wb') as f:
  f.setparams((1,2,sr,0,'NONE','NONE'))
  def sample(t):
   result=0
   for start,hz in notes:
    u=t-start
    if u<0:continue
    phase=u*math.tau*hz
    if name=='unlock':
     result+=random.uniform(-1,1)*math.exp(-u*103)*.78+math.sin(phase)*math.exp(-u*25)
    else:
     result+=(math.sin(phase)+.23*math.sin(phase*2.005))*min(1,u*190)*math.exp(-u*6)
   return int(math.tanh(result*.6)*23500)
  f.writeframes(b''.join(struct.pack('<h',sample(i/sr)) for i in range(int(sr*(.53 if name=='unlock' else 1.45)))))
