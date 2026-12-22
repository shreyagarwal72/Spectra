---
name: spectra-showcase-video
description: Create or update a vertical Material 3 Expressive showcase video for the Spectra Android app, with motion graphics and sound effects, rendered from code. Use when asked for a release, feature or promo video for Spectra.
---

# Spectra showcase video

Make the video from code: an HTML page drawn frame by frame, filmed with Playwright, encoded with FFmpeg.
Do NOT use Google Flow, Veo or any other AI video, image or music generator.

## Output
- 1080x1920, 30 fps, H.264 + AAC, about 46 seconds
- File: `Spectra_v<VERSION>_Showcase.mp4`

## Steps
1. Ask for the version label if it was not given. Never guess it.
2. Check facts in the repo first: `app/build.gradle.kts`, `release-notes/`, `HomeScreen.kt` (feature list) and the UI code of every feature shown. Show only features that exist. Use "New" only for features added since the last stable release.
3. Create a work folder OUTSIDE the app source, for example `~/spectra-video`. Save the three code files below into it exactly as written.
4. Install tools and copy assets:
```bash
export SPECTRA_REPO=/path/to/Spectra
pip install playwright numpy pillow
python -m playwright install chromium
ffmpeg -version   # install FFmpeg if missing
cp "$SPECTRA_REPO/app/src/main/res/font/nunito_variable.ttf" n.ttf
cp "$SPECTRA_REPO/docs/readme/prism.png" icon.png
```
5. Edit the text and scenes in `v.html` for this release (see Editing).
6. Run `python render.py stills`, then open `sheet.jpg` and look at it. Fix overlaps, clipped text and wrong labels. Repeat until clean. The still times are in `ts` inside `render.py`; change them if scene lengths change.
7. Render and add sound:
```bash
python render.py all
python audio.py
ffmpeg -y -i video.mp4 -i a.wav -c:v copy -af loudnorm=I=-15:TP=-1.5 -ar 48000 -c:a aac -b:a 192k -shortest Spectra_v<VERSION>_Showcase.mp4
```
8. Check the final file with `ffprobe`, and view several frames from it.
9. Give the user the video. Say that the phone screens are redrawn mockups, not screen recordings, and that you have not listened to the audio. Do not commit or push anything unless asked (a push to `main` starts a release).

## Design rules
- Background `#3b1046` with slowly turning scalloped M3E shapes. Accent pink `#ffa8e0`, UI purple `#d0bcff`, dark surfaces `#141218` / `#2b2930`.
- Font: Nunito, weight 900-1000 for headlines.
- Each feature scene: small chip, two-line headline, one short line of text, phone mockup showing one clear action.
- Motion: spring pop-ins, short slide between scenes. Every frame must depend only on time `t` (no CSS animations, no random values), so renders are repeatable.
- Sound: the app's own `sfx_*.ogg` on taps and toggles, plus whoosh and hit on scene changes, shutter, power-down and a quiet beat, all generated in code. No downloaded music.

## Editing
- Scene order and length: the `S` list near the end of `v.html`. Each entry is `[seconds, draw function]`.
- Headline text: the `feat(chip, line1, line2, subtitle, screen)` calls.
- Version text: search `v2.5` in `v.html` (intro and end card).
- End card: GitHub link and Unknown Labs (`t.me/unknown_labs`). The icon is a plain paper plane. Use the official Telegram logo only if the user supplies the file.
- "And many more" grid: the list `L` inside `more(t)`.
- Sound timing: `audio.py` reads scene lengths from `scenes.json`. Effects are placed by scene number (`starts[n]`), so move them if you add, remove or reorder scenes.

## Code

### v.html
```html
<!doctype html><meta charset=utf-8><style>
@font-face{font-family:N;src:url(n.ttf);font-weight:200 1000}
*{margin:0;padding:0;box-sizing:border-box;font-family:N}
body{width:1080px;height:1920px;overflow:hidden;background:#3b1046;color:#fff}
.a{position:absolute}.sc{position:absolute;inset:0;overflow:hidden}
.chip{position:absolute;left:70px;top:90px;background:#ffffff22;border-radius:99px;padding:14px 32px;font-size:34px;font-weight:900;color:#ffaee0}
h1{position:absolute;left:70px;top:185px;font-size:104px;line-height:1.02;font-weight:1000;letter-spacing:-3px;width:960px}
h1 b{color:#ffa8e0;display:block}
.sub{position:absolute;left:74px;top:418px;font-size:38px;font-weight:700;color:#e8d3ee;width:940px}
.ph{position:absolute;left:190px;top:530px;width:700px;height:1330px;border-radius:92px;background:#08070a;border:4px solid #4a4350;box-shadow:0 50px 100px #0009;padding:18px}
.scr{position:relative;width:100%;height:100%;border-radius:72px;overflow:hidden;background:#141218}
.cam{position:absolute;left:50%;top:26px;width:34px;height:34px;margin-left:-17px;border-radius:50%;background:#000;z-index:9}
.st{position:absolute;left:52px;top:26px;font-size:28px;font-weight:900;z-index:8}
.r{position:absolute;border-radius:48px;background:#2b2930;display:flex;align-items:center;font-weight:800;font-size:31px}
.c{justify-content:center;text-align:center;flex-direction:column}
.p{background:#d0bcff;color:#33196b}.pc{background:#4f378b}
small{display:block;font-size:24px;font-weight:700;opacity:.75}
svg{display:block;flex:none}
</style><body><div id=bg></div><div id=root></div><script>
const I=(d,s=48,c='currentColor')=>`<svg width=${s} height=${s} viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">${d}</svg>`;
const ic={pow:'<path d="M12 3v8M7 6a8 8 0 1 0 10 0"/>',re:'<path d="M20 12a8 8 0 1 1-3-6.2M20 3v5h-5"/>',sos:'<path d="M12 4v16M5 8l14 8M19 8L5 16"/>',lock:'<rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
wifi:'<path d="M3 9a14 14 0 0 1 18 0M6.5 13a9 9 0 0 1 11 0M10 17a4 4 0 0 1 4 0"/>',bt:'<path d="M7 7l10 10-5 4V3l5 4L7 17"/>',torch:'<path d="M7 3h10v4l-3 4v10h-4V11L7 7z"/>',moon:'<path d="M20 14A8 8 0 1 1 10 4a7 7 0 0 0 10 10z"/>',
music:'<path d="M9 18V5l11-2v12"/><circle cx="6" cy="18" r="3"/><circle cx="17" cy="15" r="3"/>',bell:'<path d="M6 17V11a6 6 0 0 1 12 0v6l2 1H4zM10 21h4"/>',alarm:'<circle cx="12" cy="13" r="8"/><path d="M12 9v4l3 2M4 5l3-2M20 5l-3-2"/>',call:'<path d="M5 3h4l2 5-3 2a12 12 0 0 0 6 6l2-3 5 2v4c0 1-1 2-2 2A17 17 0 0 1 3 5c0-1 1-2 2-2z"/>',
spark:'<path d="M12 2c1 6 4 9 10 10-6 1-9 4-10 10-1-6-4-9-10-10 6-1 9-4 10-10z"/>',cam:'<rect x="3" y="7" width="18" height="13" rx="3"/><circle cx="12" cy="13.5" r="3.5"/><path d="M8 7l2-3h4l2 3"/>',check:'<path d="M5 12l5 5 9-10"/>',tap:'<circle cx="12" cy="12" r="3"/><circle cx="12" cy="12" r="9"/>',bat:'<rect x="7" y="5" width="10" height="16" rx="2"/><path d="M10 3h4"/>',eq:'<path d="M6 4v16M12 4v16M18 4v16M3 9h6M9 15h6M15 8h6"/>',snow:'<path d="M12 3v18M4 7.5l16 9M20 7.5l-16 9"/>',gauge:'<path d="M4 18a9 9 0 1 1 16 0M12 14l4-5"/>'};
const cl=x=>Math.max(0,Math.min(1,x)),out=x=>1-Math.pow(1-cl(x),3);
const sp=x=>{x=cl(x);return x==0?0:1-Math.exp(-7*x)*Math.cos(9*x)};
const R=(x,y,w,h,inner='',cls='',st='')=>`<div class="r ${cls}" style="left:${x}px;top:${y}px;width:${w}px;height:${h}px;${st}">${inner}</div>`;
const pop=(t,d,html)=>{const k=sp((t-d)/.7),o=cl((t-d)/.15);return `<div class=a style="inset:0;opacity:${o};transform:translateY(${(1-k)*90}px)">${html}</div>`};
const blob=(x,y,s,rot,c,n=9,amp=.09)=>{let p='';for(let i=0;i<=180;i++){const a=i/180*6.2832,r=50*(1-amp+amp*Math.cos(n*a));p+=(i?'L':'M')+(50+r*Math.cos(a)).toFixed(2)+' '+(50+r*Math.sin(a)).toFixed(2)}return `<svg class=a style="left:${x}px;top:${y}px;transform:rotate(${rot}deg)" width=${s} height=${s} viewBox="0 0 100 100"><path d="${p}Z" fill="${c}"/></svg>`};
const head=(t,chip,a,b,sub)=>`<div class=chip style="opacity:${cl(t*5)}">${chip}</div><h1 style="transform:translateY(${(1-sp(t/.8))*70}px);opacity:${cl(t*5)}">${a}<b>${b}</b></h1><div class=sub style="opacity:${out((t-.35)*2.5)}">${sub}</div>`;
const phone=(t,inner,st='')=>`<div class=ph style="transform:translateY(${(1-sp(t/1.1))*500}px) rotate(${(1-out(t/1.2))*5}deg) scale(${1+.025*cl(t/5)})"><div class=scr style="${st}"><div class=cam></div><div class=st>12:30</div>${inner}</div></div>`;
// screen is 656 x 1286
function ai(t){let h=`<div class=a style="left:44px;top:100px;font-size:52px;font-weight:1000">Spectra AI</div>`+blob(525,95,80,t*40,'#d0bcff',8,.12);
const q="Which apps drain my battery?";const n=Math.floor(cl((t-.7)/1.1)*q.length);
if(t>.6)h+=R(150,210,466,110,q.slice(0,n),'p c','padding:0 30px;font-size:30px');
if(t>1.9&&t<2.7)h+=R(40,350,360,90,'Reading your device…','c','font-size:27px;opacity:'+(.6+.4*Math.sin(t*14)));
h+=pop(t,2.7,R(40,350,540,300,'<div style="width:100%;padding:0 36px">Checking running apps<small style="margin:14px 0">Spectra AI reads your device with tools,<br>then asks before it changes anything.</small></div>'));
h+=pop(t,3.5,R(40,675,540,250,'<div style="width:100%;padding:0 36px">Allow this action?<div style="display:flex;gap:16px;margin-top:30px"><span style="background:#4a4458;border-radius:60px;padding:18px 44px">Deny</span><span style="background:#d0bcff;color:#33196b;border-radius:60px;padding:18px 44px;transform:scale('+(t>4.3&&t<4.55?.9:1)+')">Allow once</span></div></div>','pc'));
['Free up storage','What drains my battery?','Make animations faster'].forEach((s,i)=>h+=pop(t,.2+i*.12,R(40,960+i*88,420,72,s,'c','font-size:27px')));
return h+R(40,1228-0,576,0,'')}
function vol(t){const lv=.35+.4*out((t-1)/.7)-.2*out((t-2.1)/.6);let h=`<div class=a style="inset:0;background:linear-gradient(160deg,#27456b,#6b3a68 55%,#2a1630)"></div><div class=cam></div><div class=st>12:30</div>`;
const full=t>2.9;
if(!full){const x=(1-sp((t-.5)/.7))*220;h+=`<div class=a style="inset:0;transform:translateX(${x}px)">`+R(490,250,136,760,'','','border-radius:68px;background:#211f26ee')+R(508,350,100,540,`<div class=a style="left:0;bottom:0;width:100%;height:${lv*100}%;background:#d0bcff;border-radius:34px"></div><div class=a style="left:26px;bottom:24px;color:#33196b">${I(ic.music)}</div>`,'','border-radius:42px;overflow:hidden;background:#4a4458')+R(522,265,72,72,I(ic.bell,38),'c')+R(522,915,72,72,'•••','c')+`</div>`}
else{const u=t-2.9;h+=pop(u,0,R(24,260,608,960,'','','background:#211f26f2'));
[['music','Media',.75],['call','Call',.55],['bell','Ring',.65],['alarm','Alarm',.45]].forEach(([k,n,v],i)=>{const y=330+i*190,w=v*out((u-.1-i*.1)/.7);h+=pop(u,.05+i*.08,`<div class=a style="left:70px;top:${y}px;font-size:30px;font-weight:900">${n}</div>`+R(60,y+50,536,104,`<div class=a style="left:0;top:0;height:100%;width:${Math.max(.18,w)*100}%;background:#d0bcff;border-radius:36px"></div><div class=a style="left:30px;color:#33196b">${I(ic[k])}</div>`,'','overflow:hidden;background:#4a4458;border-radius:36px'))})}
return h}
function cc(t){const d=sp((t-.6)/.9);let h=`<div class=a style="inset:0;background:linear-gradient(200deg,#2c5a63,#4b2d73 60%,#241030)"></div><div class=cam></div><div class=a style="inset:0;transform:translateY(${(d-1)*1300}px);background:#141218ee"><div class=st>12:30</div>`;
h+=`<div class=a style="left:40px;top:100px;font-size:46px;font-weight:1000">Control Center</div>`;
const br=.25+.55*out((t-2.2)/.9);h+=R(32,190,592,112,`<div class=a style="left:0;top:0;height:100%;width:${br*100}%;background:#d0bcff;border-radius:56px"></div><div class=a style="left:34px;color:#33196b">${I('<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.5 1.5M17.500 17.500L19 19M19 5l-1.500 1.500M6.500 17.500L5 19"/>')}</div>`,'','overflow:hidden');
[['wifi','Internet',1.5],['bt','Bluetooth',0],['torch','Torch',3.1],['moon','Do Not Disturb',3.9]].forEach(([k,n,on],i)=>{const a=on&&t>on;h+=pop(t,.8+i*.08,R(32+(i%2)*302,330+Math.floor(i/2)*150,290,130,`<span style="margin:0 20px">${I(ic[k])}</span><span style="font-size:26px">${n}</span>`,a?'p':'',a?'border-radius:34px':''))});
h+=pop(t,1.2,R(32,640,592,270,`<div style="width:100%;padding:0 36px">Now playing<small>Media controls</small><div style="display:flex;align-items:center;gap:20px;margin-top:30px"><span style="background:#d0bcff;color:#33196b;border-radius:30px;padding:14px 36px">▶</span><svg width=370 height=40><path d="${Array.from({length:60},(_,i)=>(i?'L':'M')+i*6+' '+(20+9*Math.sin(i*.8-t*8))).join('')}" stroke="#d0bcff" stroke-width=6 fill=none /></svg></div></div>`,'pc'));
h+=pop(t,1.35,R(32,935,592,150,`<div style="width:100%;padding:0 36px">Notifications<small>Grouped, with action buttons</small></div>`));
return h+'</div>'}
function pm(t){let h=`<div class=a style="inset:0;background:linear-gradient(160deg,#27456b,#6b3a68 55%,#2a1630);filter:blur(30px)"></div><div class=a style="inset:0;background:#0008"></div><div class=cam></div>`;
h+=pop(t,.5,R(58,290,540,690,'','','border-radius:90px;background:#2b2930ee'));
[['pow','Power off'],['re','Restart'],['sos','Emergency'],['lock','Lock']].forEach(([k,n],i)=>{const x=108+(i%2)*236,y=340+Math.floor(i/2)*240,s=(i==0&&t>3.4&&t<3.65)?.88:1;h+=pop(t,.65+i*.12,R(x,y,204,170,I(ic[k],64),'c',`background:${i==2?'#8c1d18':'#36343b'};border-radius:60px;transform:scale(${s})`)+`<div class=a style="left:${x}px;width:204px;text-align:center;top:${y+180}px;font-size:28px;font-weight:800">${n}</div>`)});
h+=pop(t,1.15,R(158,860,340,80,'System power menu','c','background:#4a4458;font-size:28px'));
if(t>3.65)h+=pop(t,3.65,R(70,1010,516,200,'Power off?<small>It asks before it acts</small>','c pc'));
return h}
function intr(t){if(t<2.3){let h=`<div class=a style="left:0;width:100%;top:190px;text-align:center;font-size:40px;font-weight:900">${t>1.7?'<span style="color:#ffb4ab">Wrong PIN</span>':'Enter PIN'}</div>`;const n=Math.min(4,Math.floor(cl((t-.5)/1.1)*4.01));
for(let i=0;i<4;i++)h+=R(218+i*62+(t>1.7?Math.sin(t*50)*14*cl(2.2-t):0),290,34,34,'',i<n?'p':'');
'123456789 0'.split('').forEach((k,i)=>{if(k!=' ')h+=R(98+(i%3)*165,430+Math.floor(i/3)*165,130,130,k,'c','font-size:46px')});return h}
const u=t-2.3;let h=`<div class=a style="left:44px;top:100px;font-size:50px;font-weight:1000">Intruder Selfie</div>`;
h+=pop(u,.1,R(32,200,592,790,'','',''));
h+=pop(u,.2,R(62,230,532,570,`<svg width=532 height=570 viewBox="0 0 100 107"><rect width=100 height=107 fill="#4a4458"/><circle cx=50 cy=43 r=21 fill="#938f99"/><path d="M12 107c3-30 22-39 38-39s35 9 38 39z" fill="#938f99"/><path d="M8 20V8h12M80 8h12v12M92 87v12H80M20 99H8V87" stroke="#ffb4ab" stroke-width=2 fill=none /></svg>`,'c','overflow:hidden;border-radius:40px')+`<div class=a style="left:70px;top:830px;font-size:34px;font-weight:900">Wrong unlock attempt<small>Front camera photo</small></div>`);
h+=pop(u,.7,R(32,1020,592,150,'<span style="margin:0 28px">'+I(ic.cam)+'</span><span>App log<small>Optional list of apps opened</small></span>'));
return h+`<div class=a style="inset:0;background:#fff;opacity:${1-cl(u/.35)}"></div>`}
function fs(t){let h='';if(t<2.6){const o=out((t-.8)/.4);h=`<div class=a style="inset:0;background:#000;opacity:${o}"></div><div class=cam></div>`;
if(t<.9)h+=R(108,500,440,200,I(ic.pow,70)+'Power off','c');
else{h+=`<svg class=a style="left:258px;top:480px;transform:rotate(${t*330}deg)" width=140 height=140 viewBox="0 0 50 50"><circle cx=25 cy=25 r=20 fill=none stroke="#d0bcff" stroke-width=5 stroke-dasharray="75 60" stroke-linecap=round /></svg><div class=a style="width:100%;text-align:center;top:660px;font-size:40px;font-weight:800">Powering off…</div>`}}
else{const u=t-2.6;h=`<div class=a style="inset:0;background:#000"></div><div class=a style="width:100%;text-align:center;top:200px;font-size:36px;font-weight:900;color:#ffa8e0;opacity:${cl(u*3)}">Looks off. Still on.</div>`;
[['lock','Screen locked'],['bell','Alerts silenced'],['check','Tracking keeps running'],['cam','Selfie on 3 wrong PINs'],['sos','Duress PIN sends silent SOS']].forEach(([k,n],i)=>h+=pop(u,.15+i*.28,R(48,320+i*164,560,140,`<span style="margin:0 30px;color:#d0bcff">${I(ic[k])}</span>${n}`,'','background:#1d1b20')))}return h}
function more(t){const L=[['tap','Back Tap'],['gauge','Live FPS'],['eq','Equalizer'],['snow','Debloater'],['bat','Charging Animation'],['torch','Shake Torch'],['moon','Extra Dim'],['call','Fake Call'],['wifi','Hotspot Manager'],['music','Sound Master'],['lock','Lock Screen Widgets'],['re','Settings Time Machine']];
let h=head(t,'And many more','Tweak it','your way.','');L.forEach(([k,n],i)=>{const x=60+(i%2)*490,y=520+Math.floor(i/2)*205;h+=pop(t,.35+i*.16,R(x,y,470,180,`<span style="margin:0 26px;color:${['#ffa8e0','#ffd166','#d0bcff','#8fe0cf'][i%4]}">${I(ic[k],60)}</span><span style="font-size:30px;line-height:1.15">${n}</span>`,'','background:#26112f;border-radius:'+(i%3?48:90)+'px'))});return h}
const logo=(t,y,s)=>`<img src=icon.png class=a style="left:${540-s/2}px;top:${y}px;width:${s}px;transform:scale(${sp(t/1)}) rotate(${(1-out(t/1.2))*-120}deg)">`;
const mid=(y,sz,txt,t,d,c='#fff')=>`<div class=a style="width:1080px;text-align:center;top:${y}px;font-size:${sz}px;font-weight:1000;color:${c};opacity:${cl((t-d)*4)};transform:translateY(${(1-sp((t-d)/.8))*80}px)">${txt}</div>`;
const intro=t=>blob(140,300,800,t*14,'#5b2268',10,.07)+logo(t,490,420)+mid(1010,190,'Spectra',t,.5)+mid(1250,120,'v2.5 is here',t,1.1,'#ffa8e0')+mid(1450,42,'Material 3 Expressive tweaks for Android',t,1.7);
const end=t=>blob(140,250,800,t*14,'#5b2268',10,.07)+logo(t,430,430)+mid(940,150,'Spectra v2.5',t,.3)+mid(1160,62,'Update now',t,.8,'#ffa8e0')+pop(t,1.1,R(110,1330,860,150,'github.com/shreyagarwal72/Spectra','c p','font-size:42px;border-radius:99px'))+pop(t,1.4,`<div class=a style="left:190px;top:1540px;width:700px;display:flex;align-items:center;justify-content:center;gap:34px"><div style="width:130px;height:130px;border-radius:50%;background:#2f9fe0;display:flex;align-items:center;justify-content:center">${I('<path d="M3 11L21 4l-4 16-6-5zM11 15l10-11M11 15v5l3-3"/>',76,'#fff')}</div><div style="font-size:60px;font-weight:1000;line-height:1.15">Unknown Labs<div style="font-size:38px;font-weight:800;color:#9fd8ff">t.me/unknown_labs</div></div></div>`);
const feat=(chip,a,b,sub,f,full)=>t=>head(t,chip,a,b,sub)+phone(t,f(t));
const S=[[3.6,intro],[6,feat('New','Meet','Spectra AI','Bring your own API key. It asks before acting.',ai)],[5.4,feat('Volume','Volume,','the M3E way','Side pill that opens into a full panel.',vol)],[5.4,feat('Quick settings','Custom','Control Center','Live-blur panel that replaces the system shade.',cc)],[5,feat('Power','M3E','Power Menu','Blurred dialog with big expressive buttons.',pm)],[5.4,feat('Security','Intruder','Selfie','See who tried to unlock your phone.',intr)],[6,feat('Anti-theft','Fake','Shutdown','Make a thief think your phone is off.',fs)],[4.8,more],[4.4,end]];
const TOTAL=S.reduce((a,s)=>a+s[0],0);
function seek(T){let a=0,i=0;while(i<S.length-1&&T>=a+S[i][0])a+=S[i++][0];const t=T-a,d=S[i][0];
bg.innerHTML=blob(620,-260,820,T*7,'#521a63')+blob(-380,1250,900,-T*6,'#4c175a',7)+blob(955,505,150,T*35,'#e57ab8',10,.12)+blob(40,1760,120,-T*30,'#ffd166',6,.14);
const x=i<S.length-1?Math.pow(cl((t-d+.25)/.25),2):0;
root.innerHTML=`<div class=sc style="opacity:${1-x};transform:translateX(${-x*160}px)">${S[i][1](t)}</div>`}
</script>
```

### render.py
```python
import sys,subprocess,json,pathlib
HERE=pathlib.Path(__file__).resolve().parent
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b=p.chromium.launch(args=['--allow-file-access-from-files']);pg=b.new_page(viewport={'width':1080,'height':1920})
    errs=[];pg.on('pageerror',lambda e:errs.append(str(e)))
    pg.goto((HERE/'v.html').as_uri());pg.evaluate('document.fonts.ready')
    total=pg.evaluate('TOTAL');print(total,errs)
    json.dump(pg.evaluate('S.map(s=>s[0])'),open('scenes.json','w'))
    if sys.argv[1]=='stills':
        from PIL import Image;import io
        ts=[2.8,8.6,11.4,14,18,23.4,24.8,28.5,30.2,34.6,40,44.5]
        S=Image.new('RGB',(2160,2880))
        for i,t in enumerate(ts):
            pg.evaluate(f'seek({t})');im=Image.open(io.BytesIO(pg.screenshot())).resize((540,960));S.paste(im,((i%4)*540,(i//4)*960))
        S.save('sheet.jpg');print(errs)
    else:
        f=subprocess.Popen('ffmpeg -loglevel error -y -f image2pipe -framerate 30 -i - -c:v libx264 -crf 19 -preset veryfast -pix_fmt yuv420p video.mp4'.split(),stdin=subprocess.PIPE)
        for i in range(round(total*30)):
            pg.evaluate(f'seek({i/30})');f.stdin.write(pg.screenshot(type='jpeg',quality=92))
        f.stdin.close();f.wait();print(errs)
```

### audio.py
```python
import numpy as np,subprocess,wave,json,os
D=json.load(open("scenes.json"));REPO=os.environ.get("SPECTRA_REPO",".")
SR=48000;T=sum(D);mix=np.zeros((int(SR*T),2));rng=np.random.default_rng(1)
def add(t,x,g=1,pan=0):
    i=int(t*SR);n=min(len(x),len(mix)-i)
    mix[i:i+n,0]+=x[:n]*g*(1-pan*.5);mix[i:i+n,1]+=x[:n]*g*(1+pan*.5)
def tm(d):return np.arange(int(d*SR))/SR
def sfx(n):
    r=subprocess.run(['ffmpeg','-v','error','-i',f'{REPO}/app/src/main/res/raw/sfx_{n}.ogg','-f','f32le','-ac','1','-ar',str(SR),'-'],capture_output=True).stdout
    x=np.frombuffer(r,np.float32).astype(float);return x/(np.abs(x).max()+1e-9)
def noise(d):return rng.standard_normal(int(d*SR))
def whoosh(d=.55):
    n=noise(d);y=np.zeros_like(n);v=0;p=np.linspace(0,1,len(n));a=.01+.25*np.sin(np.pi*p)**2
    for i in range(len(n)):v+=a[i]*(n[i]-v);y[i]=v
    return y*np.sin(np.pi*p)**2/np.abs(y).max()
def boom():
    t=tm(1.4);return np.sin(2*np.pi*(42*t+50*(1-np.exp(-t*12))/12))*np.exp(-t*3.5)
def chime(fs):
    t=tm(1.6);return sum(np.sin(2*np.pi*f*t)*np.exp(-t*4)*(t>i*.07) for i,f in enumerate(fs))/len(fs)
def shutter():
    x=np.zeros(int(.25*SR))
    for s in (0,.11):
        n=noise(.05)*np.exp(-tm(.05)*110);i=int(s*SR);x[i:i+len(n)]+=n
    return x/np.abs(x).max()
def down():
    t=tm(1.1);f=600*np.exp(-t*2.5)+40;return np.sin(2*np.pi*np.cumsum(f)/SR)*np.exp(-t*1.5)
def buzz():
    t=tm(.4);return np.sign(np.sin(2*np.pi*110*t))*(np.sin(2*np.pi*5*t)>0)*.5
# music bed: 100 bpm, Am-F-C-G
beat=.6
for b in range(int(T/beat)):
    t0=b*beat;ch=[(220,261.6,329.6),(174.6,220,261.6),(261.6,329.6,392),(196,246.9,293.7)][(b//4)%4]
    quiet=.25 if sum(D[:6])+.8<t0<sum(D[:6])+3.6 else 1
    if t0>=3.6 and t0<sum(D[:-1]):
        k=tm(.25);add(t0,np.sin(2*np.pi*(50*k+70*(1-np.exp(-k*30))/30))*np.exp(-k*14),.22*quiet)
        h=np.diff(noise(.06),prepend=0)*np.exp(-tm(.06)*70);add(t0+beat/2,h,.025*quiet,.4)
        s=tm(.5);add(t0,np.sin(2*np.pi*ch[0]/2*s)*np.minimum(1,s*40)*np.exp(-s*4),.12*quiet)
    if b%4==0:
        s=tm(beat*4+.4);env=np.minimum(1,s*2)*np.minimum(1,(s[-1]-s)*2.5)
        add(t0,sum(np.sin(2*np.pi*f*s)+.3*np.sin(4*np.pi*f*s) for f in ch)*env,.025*quiet)
    n=tm(.18);add(t0+beat*.5,np.sin(2*np.pi*ch[b%3]*2*n)*np.exp(-n*22),.04*quiet,-.5)
starts=np.cumsum([0]+D[:-1])
for s in starts[1:]:add(s-.35,whoosh(),.28);add(s,boom(),.28)
add(0,whoosh(.9),.25);add(.5,boom(),.5);add(1.1,chime([523,659,784,1047]),.35)
def u(n,t,g=.4):add(t,sfx(n),g)
a=starts[1]
for i in range(22):u('slider_tick',a+.7+i*.05,.1)
u('confirm',a+1.8);u('open',a+2.7,.3);u('select',a+3.5);u('click',a+4.3,.6);u('success',a+4.5)
a=starts[2];u('open',a+.55)
for i in range(7):u('slider_tick',a+1+i*.09,.35)
for i in range(4):u('slider_tick',a+2.1+i*.1,.35)
u('nav',a+2.9,.6)
for i in range(4):u('select',a+3+i*.1,.2)
a=starts[3];add(a+.55,whoosh(.7),.25);u('toggle_on',a+1.5,.5)
for i in range(8):u('slider_tick',a+2.2+i*.1,.3)
u('toggle_on',a+3.1,.5);u('toggle_on',a+3.9,.5)
a=starts[4];u('open',a+.5,.5)
for i in range(4):u('select',a+.65+i*.12,.2)
u('click',a+3.4,.6);u('confirm',a+3.65)
a=starts[5]
for i in range(4):u('click',a+.5+(i+1)*.27,.4)
add(a+1.7,buzz(),.2);add(a+2.3,shutter(),.6);add(a+2.35,boom(),.35)
a=starts[6];u('click',a+.8,.6);add(a+.9,down(),.3)
for i in range(5):u('success' if i==4 else 'select',a+2.75+i*.28,.3)
a=starts[7]
for i in range(12):u('click',a+.35+i*.16,.22)
a=starts[8];add(a+.3,chime([523,659,784,1047]),.45);u('success',a+1.1,.3)
mix*=np.minimum(1,(T-np.arange(len(mix))/SR)/1.2)[:,None]
mix=np.tanh(mix*1.3);mix*=.9/np.abs(mix).max()
w=wave.open('a.wav','wb');w.setnchannels(2);w.setsampwidth(2);w.setframerate(SR);w.writeframes((mix*32767).astype(np.int16).tobytes());w.close()
```
