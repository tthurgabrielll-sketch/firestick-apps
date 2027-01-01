const fs=require('fs'),vm=require('vm'),assert=require('assert');
const source=fs.readFileSync('app/src/main/assets/shield.js','utf8');
function sandbox(compat=false){
 const handlers={},window={__internetCompat:compat};let style=null,blocked=0;
 const document={documentElement:{appendChild(e){style=e}},head:null,hidden:false,createElement(){return{}},getElementById(){return style},addEventListener(k,f){handlers[k]=f},querySelector(){return null}};
 vm.runInNewContext(source,{window,document,location:{hostname:'example.test',origin:'https://example.test',href:'https://example.test/'},URL,setInterval(){}});
 let target='_blank';const anchor={href:'https://example.test/watch',protocol:'https:',getAttribute(){return target},setAttribute(k,v){target=v}};
 const event={isTrusted:true,target:{closest(){return anchor}},preventDefault(){blocked++},stopImmediatePropagation(){}};
 handlers.click(event);assert.equal(target,'_self');assert.equal(blocked,0);
 target='_blank';handlers.click({...event,isTrusted:false});assert.equal(blocked,1);
 if(compat)assert.equal(style,null);else{assert(style);assert(!style.textContent.includes('.ad-container'));assert(!style.textContent.includes('.ad-overlay'));}
}
sandbox();sandbox(true);console.log('PASS: trusted navigation, popup blocking, safe selectors, compatibility');

(async function youtube(){
 const descriptor=()=>({playerAds:[{}],adPlacements:[{}],adSlots:[{}],playabilityStatus:{status:'OK'},streamingData:{formats:[{itag:22}]},captions:{language:'pt'},videoDetails:{videoId:'abc'}});
 function model(hostname='m.youtube.com',allow=false){
   const handlers={}, observers=[];
   let style,ad=false,enabled=false,skips=0;
   const b={get disabled(){return !enabled},getAttribute(){return null},getClientRects(){return [{}]},click(){skips++}};
   const player={matches(){return ad},isConnected:true,querySelectorAll(){return [b]}};
   const document={readyState:'complete',documentElement:{appendChild(e){style=e}},hidden:false,createElement(){return{}},getElementById(){return style},addEventListener(k,f){handlers[k]=f},querySelector(){return player}};
   class MutationObserver{constructor(cb){this.cb=cb;observers.push(this)}observe(node){this.node=node}disconnect(){this.node=null}}
   class Xhr{
     open(m,url){this.url=url;this.readyState=4;this.status=200;this.responseType='text'}
     get response(){return this.responseType==='json'?descriptor():this.responseText}
     get responseText(){return JSON.stringify(descriptor())}
   }
   const fetch=async url=>({ok:true,url,json:async()=>descriptor(),text:async()=>url.includes('invalid')?'unreadable':")]}'\n"+JSON.stringify({playerResponse:descriptor()})});
   const window={__internetSiteAds:allow,fetch},location={hostname,origin:'https://'+hostname,href:'https://'+hostname+'/watch?v=example'};
   const context={window,document,location,URL,MutationObserver,XMLHttpRequest:Xhr,requestAnimationFrame:f=>f(),getComputedStyle(){return{visibility:'visible'}}};
   vm.runInNewContext(source,context);
   const wrapper=window.fetch;vm.runInNewContext(source,context);assert.strictEqual(window.fetch,wrapper);
   return {window,fetch,style,Xhr,update(show,enable){ad=show;enabled=enable;for(const o of observers)if(o.node===player)o.cb();return skips}};
 }
 function check(obj){
   assert.equal(obj.playabilityStatus.status,'OK');assert.equal(obj.videoDetails.videoId,'abc');
   assert.equal(obj.captions.language,'pt');assert.equal(obj.streamingData.formats[0].itag,22);
   for(const name of ['adSlots','playerAds','adPlacements'])assert(!(name in obj));
 }
 const req='/youtubei/v1/player?test=1';
 for(const name of ['m.youtube.com','www.youtube.com','www.youtube-nocookie.com']){
   const site=model(name),w=site.window;
   w.ytInitialPlayerResponse=descriptor();check(w.ytInitialPlayerResponse);
   const frozen=Object.freeze(descriptor());w.ytInitialPlayerResponse=frozen;assert.equal(w.ytInitialPlayerResponse,frozen);
   check(await (await w.fetch(req)).json());
   check(await (await w.fetch({url:'https://youtubei.googleapis.com/youtubei/v1/next'})).json());
   const txt=await (await w.fetch(req)).text();assert(txt.startsWith(")]}'\n"));check(JSON.parse(txt.slice(5)).playerResponse);
   assert.equal(await (await w.fetch(req+'invalid')).text(),'unreadable');
   for(const path of ['/api/timedtext','/youtubei/v1/player_other','https://cdn.test/youtubei/v1/player','https://x.googlevideo.com/videoplayback']){
     assert((await (await w.fetch(path)).json()).adSlots);
   }
   const x=new site.Xhr();x.open('POST',req);check(JSON.parse(x.responseText));check(JSON.parse(x.response));
   x.responseType='json';check(x.response);
   x.open('GET','/watch');assert(JSON.parse(x.responseText).adSlots);
   assert.equal(site.update(false,true),0);assert.equal(site.update(true,false),0);
   assert.equal(site.update(true,true),1);assert.equal(site.update(true,true),1);assert.equal(site.update(false,true),1);
 }
 const other=model('youtube.com.test');assert.strictEqual(other.window.fetch,other.fetch);
 const allowed=model('www.youtube.com',true);assert.strictEqual(allowed.fetch,allowed.window.fetch);assert(!allowed.style);
 console.log('PASS: initial, fetch, XHR, skip button, malformed data, subtitles, ordinary requests and site exception');
})().catch(e=>{console.error(e);process.exitCode=1;});
