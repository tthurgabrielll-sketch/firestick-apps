const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs'),path=require('node:path');
const guard=fs.readFileSync(path.join(__dirname,'../app/src/main/assets/protection.js'),'utf8');
(async()=>{
  let count=0,calls=[];
  const check=(v,label)=>{assert.ok(v,label);count++};
  const html={appendChild(){}};
  const document={documentElement:html,head:html,getElementById(){return null},addEventListener(){},createElement(){return {}}};
  const context=vm.createContext({
    location:{hostname:'www.youtube.com',href:'https://www.youtube.com/watch?v=abc'},
    document,MutationObserver:class{observe(){}},
    URL,Headers,Response,fetch:async(input)=>{
      calls.push(String(input));return new Response(JSON.stringify({videoDetails:{title:'Test'},streamingData:{formats:[{url:'https://r1.googlevideo.com/videoplayback?x=1'}]},adPlacements:[{}],playerAds:[{}],adSlots:[{}]}),{headers:{'content-type':'application/json'}})
    },
    open:()=>({}),console
  });
  vm.runInContext('window=globalThis;',context);
  vm.runInContext(guard,context);
  check(vm.runInContext('window.open("https://ads.example")===null',context),'window.open cancelled');
  const ad=await vm.runInContext('fetch("https://googleads.g.doubleclick.net/pagead/p")',context);
  check(ad.status===204 && calls.length===0,'ad fetch never reaches network');
  const observed=await vm.runInContext('fetch("https://cdn77.srv224.com/ee314b03.js")',context);
  check(observed.status===204 && calls.length===0,'observed third-party script fetch blocked');
  const chill=await vm.runInContext('fetch("https://chillbet.example.test/banner")',context);
  check(chill.status===204 && calls.length===0,'Chillbet fetch blocked before network');
  const branded=await vm.runInContext('fetch("https://cdn.example.test/assets/chillbet-banner.webp")',context);
  check(branded.status===204 && calls.length===0,'branded asset blocked before network');
  const telemetry=await vm.runInContext('fetch("https://www.youtube.com/api/stats/ads")',context);
  check(telemetry.status===204 && calls.length===0,'ad stats never reaches network');
  const response=await vm.runInContext('fetch("https://www.youtube.com/youtubei/v1/player")',context);
  const body=await response.json();
  check(calls.length===1,'player request delivered');
  check(!('adPlacements' in body)&&!('playerAds' in body)&&!('adSlots' in body),'advertisement instructions removed');
  check(body.streamingData.formats[0].url.includes('googlevideo.com') && body.videoDetails.title==='Test','normal content retained');
  check(vm.runInContext('window.ytInitialPlayerResponse = {adPlacements:[1],videoDetails:{id:5}}; !("adPlacements" in ytInitialPlayerResponse) && ytInitialPlayerResponse.videoDetails.id===5', context),'initial data cleaned');
  check(vm.runInContext('JSON.parse(\'{ "playerAds": [1], "content": 42 }\').content===42',context),'content preserved');
  check(vm.runInContext('JSON.parse(\'{ "playerAds": [1], "content": 42 }\').playerAds===undefined',context),'JSON parse removes ad directives');
  check(vm.runInContext('JSON.parse(\'{ "items": [{"adSlotRenderer": {}},{"videoRenderer": {"id":"x"}}] }\').items.length===1',context),'ad renderers removed, video remains');
  const rawVideo=await vm.runInContext('fetch("https://r1.googlevideo.com/videoplayback?x=1")',context);
  check(rawVideo.status===200 && calls.length===2,'shared media CDN not blocked');
  console.log(count+' JavaScript checks passed');
})().catch(e=>{console.error(e);process.exit(1)});
