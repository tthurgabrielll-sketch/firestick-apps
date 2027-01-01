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
