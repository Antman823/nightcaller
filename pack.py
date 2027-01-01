import os, json, random, subprocess, wave, zipfile, hashlib
import numpy as np
from PIL import Image
random.seed(3); rng=np.random.default_rng(3)
R='pack'; A=R+'/assets/horror'
for d in ['items','models/item','textures/item','sounds']: os.makedirs(f'{A}/{d}',exist_ok=True)
json.dump({"pack":{"description":"Night Caller","pack_format":75,"min_format":75,"max_format":75}},open(R+'/pack.mcmeta','w'))
def tex(name,col,noise=8,draw=None):
    a=np.clip(np.array(col)+rng.integers(-noise,noise+1,(16,16,1)),0,255).astype(np.uint8)
    if draw: draw(a)
    Image.fromarray(a,'RGB').save(f'{A}/textures/item/{name}.png')
def face_e(a):
    a[0:4,:]=(28,22,20); a[7:9,3:6]=(225,225,215); a[7:9,10:13]=(225,225,215); a[7:9,4]=(20,20,20); a[7:9,11]=(20,20,20); a[12,5:11]=(110,60,60)
def face_h(a):
    a[5:9,2:6]=0; a[5:9,10:14]=0; a[6,4]=(255,255,255); a[6,11]=(255,255,255); a[11:15,4:12]=0
    for x in range(4,12,2): a[11,x]=(190,180,150); a[14,x+1]=(190,180,150)
tex('skin',(186,150,128)); tex('face_elias',(186,150,128),6,face_e); tex('coat',(46,40,34)); tex('pants',(30,32,40)); tex('shirt',(150,140,120))
tex('flesh',(112,110,104),18); tex('face_hollow',(112,110,104),18,face_h)
tex('paper',(205,196,170)); tex('brass',(180,145,60),20); tex('card',(60,130,170)); tex('metal',(100,100,105),15); tex('black',(25,25,28))
def box(f,t,tx,face=None):
    faces={d:{"texture":'#'+tx,"uv":[0,0,16,16]} for d in ['north','south','east','west','up','down']}
    if face: faces['north']={"texture":'#'+face,"uv":[0,0,16,16]}
    return {"from":f,"to":t,"faces":faces}
def model(name,els):
    used={v['texture'][1:] for e in els for v in e['faces'].values()}
    t={k:f'horror:item/{k}' for k in used}; t['particle']=list(t.values())[0]
    json.dump({"textures":t,"elements":els},open(f'{A}/models/item/{name}.json','w'))
    json.dump({"model":{"type":"minecraft:model","model":f"horror:item/{name}"}},open(f'{A}/items/{name}.json','w'))
def face_c(a):
    a[:]=(40,8,8); 
    for x0 in (2,6,10): a[2:4,x0:x0+3]=(240,240,200)
    a[7:15,2:14]=(5,0,0)
    for x in range(2,14,2): a[7:10,x]=(220,210,180); a[12:15,x+1]=(220,210,180)
def face_s(a):
    a[:]=(228,226,220); a[4:9,2:6]=0; a[4:9,10:14]=0; a[9:14,4]=(120,0,0); a[9:12,11]=(120,0,0); a[12,5:11]=(30,0,0)
tex('face_crawler',(40,8,8),4,face_c); tex('rot',(86,44,40),22); tex('face_still',(228,226,220),3,face_s); tex('porcelain',(222,220,214),6)
# pivot of every body part is the model centre (8,8,8)
model('elias_head',[box([4,8,4],[12,16,12],'skin','face_elias'),box([3,15,3],[13,17,13],'black'),box([5,17,5],[11,20,11],'black')])
model('elias_torso',[box([4,-4,6],[12,8,10],'coat'),box([7,0,5.8],[9,8,6],'shirt'),box([4,-9,6],[6,-4,10],'coat'),box([10,-9,6],[12,-4,10],'coat')])
model('elias_arm',[box([6,-2,6],[10,9,10],'coat'),box([6.5,-5,6.5],[9.5,-2,9.5],'skin')])
model('elias_leg',[box([6,-4,6],[10,8,10],'pants'),box([6,-4,5],[10,-2,10],'black')])
model('hollow_head',[box([4.5,8,4.5],[11.5,19,11.5],'flesh','face_hollow')])
model('hollow_torso',[box([5,-4,6.5],[11,2,9.5],'flesh'),box([3,2,5.5],[13,8,10.5],'flesh')]+[box([4,y,5],[12,y+.6,6],'black') for y in (2.5,4,5.5)])
model('hollow_arm',[box([7,-12,7],[9,9,9],'flesh')]+[box([x,-17,7],[x+.5,-12,7.5],'black') for x in (6.5,7.75,9)])
model('hollow_leg',[box([7,-4,7],[9,8,9],'flesh'),box([6.5,-4,4],[9.5,-3,10],'flesh')])
model('crawler_head',[box([4,4,3],[12,12,11],'rot','face_crawler')])
model('crawler_body',[box([4,6,-4],[12,11,18],'rot')]+[box([6,11,z],[10,13,z+1],'black') for z in (-2,2,6,10,14)])
model('crawler_limb',[box([7,-2,7],[9,9,9],'rot'),box([6,-3,5],[10,-2,11],'black')])
model('still_head',[box([4,8,4],[12,17,12],'porcelain','face_still')])
model('still_torso',[box([5,-4,6],[11,8,10],'porcelain')])
model('still_arm',[box([7,-10,7],[9,9,9],'porcelain')])
model('still_leg',[box([6.5,-4,6.5],[9.5,8,9.5],'porcelain')])
model('key',[box([3,9,7],[8,14,9],'brass'),box([7,10.5,7.5],[14,12,8.5],'brass'),box([12,8,7.5],[13,11,8.5],'brass')])
model('card',[box([3,5,7.6],[13,11,8.4],'card'),box([4,8.5,7.4],[7,10,7.6],'brass')])
model('note',[box([4,3,7.8],[12,13,8.2],'paper')]+[box([5,y,7.7],[11,y+.5,7.8],'black') for y in (5,7,9,11)])
model('lever',[box([5,2,6],[11,6,10],'metal'),box([7.25,5,7.25],[8.75,13,8.75],'black'),box([6.5,13,6.5],[9.5,15,9.5],'brass')])
model('tape',[box([2,4,6],[14,12,10],'black'),box([4,7,5.8],[7,10,6],'metal'),box([9,7,5.8],[12,10,6],'metal')])
# ---- synthesised audio ----
SR=44100
def t(d): return np.linspace(0,d,int(SR*d),False)
def noise(d,k=1):
    n=rng.standard_normal(int(SR*d)+k); n=np.convolve(n,np.ones(k)/k,'valid')[:int(SR*d)]; return n/max(1e-9,np.abs(n).max())
def env(x,a=.01,r=.1):
    e=np.ones(len(x)); na=int(a*SR); nr=int(r*SR); e[:na]=np.linspace(0,1,na); e[-nr:]*=np.linspace(1,0,nr); return x*e
def dec(d,tau): return np.exp(-t(d)/tau)
def sin(f,d): return np.sin(2*np.pi*f*t(d))
def place(d,*hits):
    o=np.zeros(int(SR*d))
    for at_,s in hits:
        i=int(at_*SR); n=min(len(s),len(o)-i); o[i:i+n]+=s[:n]
    return o
knock=(sin(95,.25)+noise(.25,60)*.8)*dec(.25,.045)
def glide(f0,f1,d,vib=0): 
    f=np.linspace(f0,f1,int(SR*d))+vib*sin(11,d); return np.sin(2*np.pi*np.cumsum(f)/SR)
S={
 'knock':place(2,(0,knock),(.5,knock),(1.0,knock)),
 'tick':place(4,*[(i*.5,noise(.03,3)*dec(.03,.006)) for i in range(8)]),
 'creak':env(np.sign(glide(70,190,1.4,25))*noise(1.4,8)*.7+glide(140,380,1.4,25)*.2,.2,.4),
 'heartbeat':place(1.2,(0,sin(55,.2)*dec(.2,.05)),(.28,sin(48,.2)*dec(.2,.05))),
 'drone':env(sin(55,8)+sin(57.5,8)+sin(82,8)*.5+noise(8,300)*.8,2,2),
 'ambience':env(noise(12,120)*.5+sin(60,12)*.05+place(12,*[(i*.22,sin(4300,.05)*dec(.05,.02)*.15) for i in range(54) if i%7<3]),1,2),
 'scream':env(glide(900,500,1.6,120)+glide(1350,760,1.6,180)*.6+noise(1.6,4)*.4,.03,.6),
 'whisper':env(noise(2,6)*(0.5+0.5*sin(5,2))*(0.6+0.4*sin(13,2)),.3,.5),
 'growl':env((glide(70,45,1.8,8)+noise(1.8,90)*1.5)*(0.6+0.4*sin(27,1.8)),.2,.5),
 'step':(sin(70,.22)+noise(.22,40))*dec(.22,.04),
 'voice':place(1.1,*[(i*.16,env((sin(f,.13)+sin(f*2,.13)*.5+sin(f*3,.13)*.25),.02,.06)) for i,f in enumerate([140,120,165,130,110,125])]),
 'sting':env((sin(220,2.5)+sin(233,2.5)+sin(466,2.5)*.6+noise(2.5,10))*dec(2.5,.7),.005,.5),
 'objective':env((sin(392,.7)+sin(587,.7)*.5)*dec(.7,.2),.01,.1),
}
S.update({
 'jumpscare':env(np.clip((glide(1400,600,1.1,300)+glide(1900,900,1.1,400)+noise(1.1,2)*1.2+sin(60,1.1))*3,-1,1),.002,.35),
 'giggle':place(1.6,*[(i*.17,env(glide(f,f*.8,.12,40),.01,.05)) for i,f in enumerate([820,900,760,880,700,640,560])]),
 'breath':place(2.4,(0,env(noise(1,14),.4,.4)),(1.2,env(noise(1.1,30),.3,.6))),
 'bang':(sin(48,1)+noise(1,25)*1.5)*dec(1,.14),
 'musicbox':place(5,*[(i*.45,(sin(f,1)+sin(f*3.01,1)*.3)*dec(1,.25)) for i,f in enumerate([880,1046,988,659,880,784,698,622,659])]),
 'chase':env(place(8,*[(i*.25,(sin(55,.2)+noise(.2,50))*dec(.2,.05)) for i in range(32)])+(sin(233,8)+sin(247,8))*.12,.05,1),
})
def face(ch,base,kind):
    im=np.zeros((64,64,4),np.uint8); y,x=np.mgrid[0:64,0:64]
    head=((x-32)/27.0)**2+((y-32)/31.0)**2<1
    im[head]=(*base,255); im[head,:3]=np.clip(im[head,:3].astype(int)+rng.integers(-22,23,(head.sum(),1)),0,255)
    for cx in (20,44):
        e=((x-cx)/8.0)**2+((y-23)/(10.0 if kind!=1 else 5))**2<1; im[e]=(0,0,0,255)
        im[((x-cx)**2+(y-23)**2)<4]=(255,240,220,255)
    mouth=((x-32)/(17.0 if kind==1 else 11.0))**2+((y-47)/13.0)**2<1; im[mouth]=(12,0,0,255)
    for tx in range(18,47,5):
        im[(mouth)&(abs(x-tx)<=1)&((y<42)|(y>53))]=(215,205,170,255)
    if kind==2:
        for cx in (20,44): im[(abs(x-cx)<2)&(y>30)&(y<44)]=(130,0,0,255)
    Image.fromarray(im,'RGBA').save(f'{A}/textures/item/{ch}.png')
face('scare_hollow',(118,116,108),0); face('scare_crawler',(96,30,26),1); face('scare_still',(226,224,216),2)
os.makedirs(R+'/assets/minecraft/font',exist_ok=True)
json.dump({"providers":[{"type":"bitmap","file":f"horror:item/scare_{n}.png","ascent":29,"height":64,"chars":[c]}
    for n,c in [('hollow','\ue000'),('crawler','\ue001'),('still','\ue002')]]},open(R+'/assets/minecraft/font/default.json','w'))
os.makedirs('/tmp/wav',exist_ok=True); sj={}
for n,x in S.items():
    x=(x/np.abs(x).max()*0.8*32767).astype(np.int16)
    with wave.open(f'/tmp/wav/{n}.wav','wb') as f: f.setnchannels(1); f.setsampwidth(2); f.setframerate(SR); f.writeframes(x.tobytes())
    subprocess.run(['ffmpeg','-y','-loglevel','error','-i',f'/tmp/wav/{n}.wav','-c:a','libvorbis',f'{A}/sounds/{n}.ogg'],check=True)
    sj[n]={"sounds":[f"horror:{n}"]}
json.dump(sj,open(A+'/sounds.json','w'))
with zipfile.ZipFile('NightCaller-ResourcePack.zip','w',zipfile.ZIP_DEFLATED) as z:
    for r,_,fs in os.walk(R):
        for f in fs: z.write(os.path.join(r,f),os.path.relpath(os.path.join(r,f),R))
print(hashlib.sha1(open('NightCaller-ResourcePack.zip','rb').read()).hexdigest(), os.path.getsize('NightCaller-ResourcePack.zip'))
