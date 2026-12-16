'use strict';
// Resolve only public Tencent Video series and numbered episodes in an isolated browser.
const fs=require('node:fs');
const {chromium}=require('playwright-core');
const {title,episode}=JSON.parse(fs.readFileSync(0,'utf8'));
const valid=x=>typeof x==='string' && /^[a-z0-9]{8,24}$/.test(x);
function series(input) {
  let name=input.normalize('NFKC').replace(/[\s\u200b《》()[\]【】]/g,'');
  const dub=/(普通话|国语|中配|中文配音|日语|日文)(?:版)?/;
  const match=name.match(dub);
  let language='';
  if(match){
    language=match[1].startsWith('日')?'日语':'普通话';
    name=name.replace(/的?(?:普通话|国语|中配|中文配音|日语|日文)(?:版)?/,'').replace(/^的/,'');
  }
  if(language && name==='火影忍者')name='火影忍者疾风传';
  return {name,language,query:language?name+language+'版':input};
}
async function resolve(browser) {
  const {name,language,query}=series(title);
  if(!name)return;
  const page=await browser.newPage({locale:'zh-CN',acceptDownloads:false});
  page.setDefaultTimeout(6500);
  await page.goto('https://v.qq.com/x/search/?q='+encodeURIComponent(query),{waitUntil:'domcontentloaded'});
  await page.locator('.pc-summary__title,.info[dt-eid="poster_rlt"]').first().waitFor({state:'attached'});
  await page.waitForTimeout(650);
  if(new URL(page.url()).origin!=='https://v.qq.com')return;
  const matches=await page.evaluate(({name,language,episode})=>{
    const norm=x=>x.normalize('NFKC').replace(/[\s\u200b·《》()[\]【】]/g,'').toLowerCase();
    const list=[];
    for(const box of document.querySelectorAll('.pc-summary__top,.info[dt-eid="poster_rlt"]')){
      const caption=box.querySelector('.pc-summary__title')?.innerText||box.innerText.split('\n')[0];
      const base=language?norm(caption).replace(/(?:普通话|国语|中配|中文配音|日语|日文)(?:版)?$/,''):norm(caption);
      if(base!==norm(name))continue;
      const row=box.closest('.row,.list-item');
      if(!row||!/电视剧|动漫|动画|(?:全|更新至)\s*\d+\s*[集话]/.test(row.innerText)||/解说|抢先看|精彩剪辑/.test(row.innerText))continue;
      const fields=new URLSearchParams(box.getAttribute('dt-params'));
      const cid=fields.get('cid');
      if(!cid||fields.get('site_id')&&fields.get('site_id')!=='qq')continue;
      let vid=null;
      for(const el of row.querySelectorAll('.episodepc')){
        const meta=new URLSearchParams(el.getAttribute('dt-params'));
        if(meta.get('cid')===cid&&Number(el.innerText.trim().split('\n')[0])===episode)vid=meta.get('vid');
      }
      const langText=row.innerText.replace(/[\s\u200b]/g,'');
      const verified=language==='普通话'?/(普通话|国语|中配|中文配音)/.test(langText):/日语|日文版/.test(langText);
      list.push({cid,vid,verified});
    }
    return language&&list.some(x=>x.verified)?list.filter(x=>x.verified):list;
  },{name,language,episode});
  if(new Set(matches.map(x=>x.cid)).size!==1)return;
  const cid=matches[0].cid;
  if(!valid(cid))return;
  let vid=matches.find(m=>valid(m.vid))?.vid;
  if(language||!vid){
    await page.goto('https://v.qq.com/x/cover/'+cid+'.html',{waitUntil:'domcontentloaded'});
    await page.locator('.episode-item-text').first().waitFor({state:'attached'});
    if(!page.url().startsWith('https://v.qq.com/x/cover/'+cid))return;
    if(language){
      const labels=await page.locator('.selected-language').allTextContents();
      const wanted=language==='普通话'?/^(普通话|国语|中配|中文配音)(版)?$/:/^(日语|日文)(版)?$/;
      if(labels.length?!labels.every(x=>wanted.test(x.trim())):!matches.some(x=>x.verified))return;
    }
    const range=await page.locator('.tab-node[title]').evaluateAll((tabs,episode)=>{
      for(const tab of tabs){
        const m=/^(\d+)\s*-\s*(\d+)$/.exec(tab.title);
        if(m&&+m[1]<=episode&&episode<=+m[2])return tab.title;
      }
    },episode);
    if(range){
      const tab=page.locator('.tab-node[title="'+range+'"]:visible').first();
      if(await tab.count() && !(await tab.evaluate(el=>el.classList.contains('tab-node-selected')))){
        await tab.click({timeout:1600});
        await page.waitForFunction(n=>[...document.querySelectorAll('.episode-item-text')].some(x=>Number(x.innerText)===n),episode,{timeout:2600});
      }
    }
    vid=await page.evaluate(({cid,episode})=>{
      for(const n of document.querySelectorAll('.episode-item-text')){
        if(Number(n.innerText)!==episode)continue;
        const item=n.closest('.episode-item');
        const prefix='video-pc_web_episode_list_'+cid+'_';
        if(item?.id.startsWith(prefix)&&item.id.endsWith('_main'))return item.id.slice(prefix.length).split('_')[0];
      }
    },{cid,episode});
  }
  if(valid(vid))process.stdout.write(cid+' '+vid);
}
(async()=>{
  const b=await chromium.launch({channel:'chrome',headless:true,args:['--mute-audio'],timeout:5000});
  const deadline=setTimeout(()=>b.close().catch(()=>{}),16500);
  try {await resolve(b)} finally{clearTimeout(deadline);await b.close()}
})().catch(()=>{process.exitCode=1});
