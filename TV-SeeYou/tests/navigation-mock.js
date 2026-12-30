/* Model of the DOM layout used to exercise the real adapter without a browser binary. */
const vm=require('vm'), fs=require('fs'), assert=require('assert'), path=require('path');
let document,changes;
class El{
 constructor(id,tag,box,parent,style={}){this.id=id;this.tagName=tag.toUpperCase();this.box=box;this.parentElement=parent;this.a={};this.isConnected=true;this.style=style;this.className='';this.disabled=false;this.scrollTop=this.scrollLeft=0;this.scrollHeight=this.clientHeight=box[3];this.scrollWidth=this.clientWidth=box[2];this.textContent='';}
 getBoundingClientRect(){let [left,top,width,height]=this.box;for(let p=this.parentElement;p;p=p.parentElement){left-=p.scrollLeft;top-=p.scrollTop}return{left,top,width,height,right:left+width,bottom:top+height}}
 getAttribute(k){return this.a[k]??null}
 setAttribute(k,v){this.a[k]=String(v)}
 removeAttribute(k){delete this.a[k]}
 matches(s){if(s.includes('[hidden]'))return false;const t=this.tagName.toLowerCase();if(s.split(',').some(x=>x.trim().startsWith(t)&&/^[a-z]+/.exec(x.trim())?.[0]===t))return true;return false}
 closest(s){for(let n=this;n;n=n.parentElement)if(n.matches(s))return n;return null}
 contains(e){for(let n=e;n;n=n.parentElement)if(n===this)return true;return false}
 focus(){document.activeElement=this;document.listeners.focusin?.({target:this})}
 scrollIntoView(){}
 appendChild(){}
 dispatchEvent(){}
}
class In extends El{get value(){return this.v||''}set value(v){this.v=v}}
let html=new El('html','html',[0,0,1000,600],null),body=new El('body','body',[0,0,1000,600],html);
let content=new El('content','div',[0,0,1000,480],body),nav=new El('bottomNav','nav',[0,530,1000,70],body,{position:'fixed'});
let input=new In('search','input',[20,10,200,55],content);input.setAttribute('placeholder','Buscar canal');input.setAttribute('type','search');
let c0=new El('c0','button',[20,100,200,55],content),c1=new El('c1','button',[20,200,200,55],content),b0=new El('b0','button',[0,530,330,70],nav),b1=new El('b1','button',[330,530,330,70],nav),b2=new El('b2','button',[660,530,330,70],nav);
let all=[input,c0,c1,b0,b1,b2];
document={body,documentElement:html,scrollingElement:html,activeElement:body,listeners:{},querySelector:()=>null,querySelectorAll:()=>all,createElement:t=>new El('style',t,[0,0,0,0],null),addEventListener(k,f){this.listeners[k]=f},elementFromPoint(x,y){return all.find(e=>{let r=e.getBoundingClientRect();return x>=r.left&&x<=r.right&&y>=r.top&&y<=r.bottom})}};
let window={innerWidth:1000,innerHeight:600,addEventListener(){}};
vm.runInNewContext(fs.readFileSync(path.join(__dirname,'../tv/assets/navigation.js'),'utf8'),{document,window,getComputedStyle:e=>({display:'block',visibility:'visible',opacity:'1',overflowY:'visible',overflowX:'visible',position:'static',...e.style}),MutationObserver:class{constructor(f){changes=f}observe(){}},HTMLInputElement:In,HTMLTextAreaElement:In,Event:class{},KeyboardEvent:class{}});
let r=window.__tvRemote,active=()=>document.activeElement.id;input.focus();assert.equal(r.target().editable,true);r.move('down');assert.equal(active(),'c0');r.move('down');assert.equal(active(),'c1');r.move('down');assert.equal(active(),'b0');r.move('right');assert.equal(active(),'b1');r.move('right');assert.equal(active(),'b2');r.move('right');assert.equal(active(),'b2');r.move('up');assert.equal(active(),'c1');assert.equal(r.focusBottom(),true);assert.equal(active(),'b0');assert.equal(r.search('Globo'),true);assert.equal(input.value,'Globo');console.log('Navigation: 11 mock DOM assertions passed');

c0.textContent='Globo';c1.textContent='Record';b0.textContent='Globo';
let selected=[];c0.click=()=>selected.push('c0');c1.click=()=>selected.push('c1');b0.click=()=>selected.push('b0');
assert.equal(r.tuneExact('Globo'),true);assert.deepEqual(selected,['c0']);
c1.textContent='Globo';assert.equal(r.tuneExact('Globo'),false);assert.deepEqual(selected,['c0']);
c1.textContent='Record';assert.equal(r.tuneExact('SBT'),false);
assert.equal(r.tuneExact('Record'),true);assert.deepEqual(selected,['c0','c1']);
console.log('Tune: exact, ambiguous, absent and navigation-excluded results passed');

// Regression: a closing update overlay may move DOM focus straight to Home.
const overlay=new El('updateModal','div',[0,0,1000,600],body,{position:'fixed'});
const understood=new El('understood','button',[425,290,150,60],overlay);understood.textContent='Entendi';
overlay.querySelectorAll=()=>[understood];
let modalOpen=true,homeActivations=0;
const originalHit=document.elementFromPoint;
document.querySelector=()=>modalOpen?overlay:null;
document.elementFromPoint=(x,y)=>modalOpen?understood:originalHit(x,y);
b0.click=()=>homeActivations++;
understood.click=()=>{modalOpen=false;overlay.isConnected=false;understood.isConnected=false;b0.focus();changes()};
b1.focus();changes();r.move('down');assert.equal(active(),'understood');
assert.equal(r.target().clicked,true);assert.equal(modalOpen,false);
assert.equal(r.target(),null);assert.equal(homeActivations,0);
console.log('Modal: focus restricted, single confirmation, no accidental Home activation passed');
