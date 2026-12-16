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

# Short spring click triggered by the crossing of a card, not a looping track.
with wave.open('app/src/main/res/raw/tick.wav','wb') as f:
 f.setparams((1,2,sr,0,'NONE','NONE'))
 def tick(t):
  attack=min(1,t*4000)
  click=.35*random.uniform(-1,1)*math.exp(-t*440)
  ring=math.sin(math.tau*1560*t)*math.exp(-t*220)+.43*math.sin(math.tau*3260*t)*math.exp(-t*310)
  return int(13500*attack*(click+ring))
 f.writeframes(b''.join(struct.pack('<h',tick(i/sr)) for i in range(int(.035*sr))))

# Black Sun: rising bass, glass harmonics and a fading octave echo.
with wave.open('app/src/main/res/raw/eclipse.wav','wb') as f:
 f.setparams((1,2,sr,0,'NONE','NONE'))
 def eclipse(t):
  bass=math.sin(math.tau*(55*t+4*(1-math.exp(-22*t))))*math.exp(-t*3)
  result=bass*.86
  for start,hz in [(0,220),(.09,329.63),(.18,440),(.29,659.26),(.43,987.77),(.62,1318.51),(.77,1760)]:
   u=t-start
   if u<0:continue
   phase=math.tau*u*hz
   result+=(math.sin(phase)+.29*math.sin(phase*2.004)+.12*math.sin(phase*3.98))*min(1,u*115)*math.exp(-u*2.8)*.41
  return int(24500*math.tanh(result)*min(1,(2.6-t)*4))
 f.writeframes(b''.join(struct.pack('<h',eclipse(i/sr)) for i in range(int(2.6*sr))))

# Short felt taps, a metallic confirmation, and progressively richer reward chords.
for name,duration,notes in [
 ('navigate',.14,[(0,380),(.029,570)]),
 ('choose',.10,[(0,760),(.012,1140)]),
 ('credit',.48,[(0,980),(.062,1470),(.105,1960)]),
 ('violet',.95,[(0,392),(.08,587),(.17,784)]),
 ('scarlet',1.45,[(0,147),(0,294),(.09,440),(.19,587),(.26,880),(.36,1175)]),
 ('gilded',1.95,[(0,196),(0,392),(.09,494),(.17,587),(.26,784),(.38,988),(.51,1568)])]:
 def tone(t):
  total=0
  for start,hz in notes:
   u=t-start
   if u<0: continue
   phase=math.tau*u*hz
   decay=max(3.6,5/duration)
   total+=(math.sin(phase)+.16*math.sin(phase*2.01)+.08*math.sin(phase*3.98))*min(1,u*310)*math.exp(-u*decay)
  return int(22500*math.tanh(.53*total)*min(1,(duration-t)*100))
 with wave.open('app/src/main/res/raw/'+name+'.wav','wb') as f:
  f.setparams((1,2,sr,0,'NONE','NONE'))
  f.writeframes(b''.join(struct.pack('<h',tone(i/sr)) for i in range(int(duration*sr))))

# Distinct sprung latches and a short air swell as the lid lifts.
def mechanical(name,duration,signal):
 with wave.open('app/src/main/res/raw/'+name+'.wav','wb') as f:
  f.setparams((1,2,sr,0,'NONE','NONE'))
  f.writeframes(b''.join(struct.pack('<h',int(27000*math.tanh(signal(i/sr))*min(1,(duration-i/sr)*160))) for i in range(round(duration*sr))))
for name,freq in [('clasp_left',790),('clasp_right',665)]:
 def clasp(t):
  total=0
  for onset,pitch,weight in [(0,1.8,.46),(.024,1,.85),(.072,.53,.28)]:
   u=t-onset
   if u<0: continue
   a=math.tau*u*freq*pitch
   total+=weight*(random.uniform(-1,1)*math.exp(-u*230)+
    (.6*math.sin(a)+.21*math.sin(2.42*a))*math.exp(-u*54)+.36*math.sin(.25*a)*math.exp(-u*36))
  return total
 mechanical(name,.19,clasp)
air=0
def lift(t):
 global air
 air=.87*air+.13*random.uniform(-1,1)
 rise=math.exp(-((t-.42)/.24)**2)
 return rise*(air*.85+.13*math.sin(math.tau*(70*t+64*t*t)))+.35*math.sin(math.tau*(66*t+2*(1-math.exp(-45*t))))*math.exp(-t*11)
mechanical('lid_rise',.77,lift)
