const mineflayer=require('mineflayer');
const assert=require('node:assert/strict');
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const port=+process.argv[2];
async function until(predicate,description,ms=7000){
 const end=Date.now()+ms;
 while(Date.now()<end){if(predicate())return;await sleep(100);}
 assert.ok(predicate(),description);
}
let bars=[]; const boss=new Map();
const bot=mineflayer.createBot({host:'127.0.0.1',port,username:'SkiesTester',version:'1.21.4',auth:'offline'});
bot.on('message',(msg,pos)=>{console.log(pos,msg.toString());if(pos==='game_info')bars.push(msg.toString());});
const nbt=require('prismarine-nbt');
function flatten(node){if(typeof node==='string')return node;if(Array.isArray(node))return node.map(flatten).join('');if(!node)return '';return (node.text||'')+flatten(node.extra);}
bot._client.on('action_bar',packet=>{
 const value=flatten(nbt.simplify(packet.text));
 bars.push(value);
 if(bars.length===1||bars.at(-2)!==value)console.log('BAR',value);
});
bot._client.on('boss_bar',packet=>{
 if(packet.action===1)boss.delete(packet.entityUUID);
 else if(packet.action===0||packet.action===3){
   const value=flatten(nbt.simplify(packet.title));boss.set(packet.entityUUID,value);console.log('BOSS',value);
 }
});
bot.on('kicked',r=>console.log('KICK',r));
bot.on('error',e=>console.error(e));
const timer=setTimeout(()=>{console.log('TIMEOUT');process.exit(1)},120000);
bot.once('spawn',async()=>{
 try{
  await sleep(2500);
  // This suite checks activation, not incoming combat damage. Prevent ambient mob deaths.
  bot.chat('/effect give SkiesTester minecraft:resistance 120 4 true');
  bot.chat('/effect give SkiesTester minecraft:instant_health 1 5 true');
  await sleep(400);
  bot.chat('/cw hud auto');await until(()=>boss.size===0&&bars.at(-1)?.includes('Flame'),'auto returns to action bar');
  bot.chat('/sw cooldown reset SkiesTester');await sleep(350);
  bot.chat('/clear SkiesTester');await sleep(600);
  for(const item of ['dash','chain','speed','shield']){bot.chat('/sw give SkiesTester '+item);await sleep(350)}
  await sleep(2000);
  const swords=bot.inventory.items().filter(item=>item.name==='netherite_sword');
  console.log('swords',swords.length,'bars',bars.slice(-4));
  assert.ok(swords.length>=4,'four grants present');
  assert.ok(bars.some(x=>(x.match(/READY/g)||[]).length>=4),'HUD has four distinct weapon segments');
  // first use speed, then shield. Defaults both use sneak-right-click.
  const activate=async(item)=>{
   await bot.equip(item,'hand');await sleep(600);
   console.log('held slot',bot.heldItem?.slot,bot.heldItem?.displayName,'sneak',bot.getControlState('sneak'));
   bot.setControlState('sneak',true);
   bot._client.write('player_input',{inputs:{shift:true}});
   // 1.21.4 still handles the legacy crouch command on some server builds.
   bot._client.write('entity_action',{entityId:bot.entity.id,actionId:'start_sneaking',jumpBoost:0});
   await sleep(400);
   await bot.look(0,Math.PI/2,true);
   bot.activateItem();await sleep(1500);bot.deactivateItem();
  }
  await activate(swords[2]);await activate(swords[3]);bot.setControlState('sneak',false);bot._client.write('entity_action',{entityId:bot.entity.id,actionId:'stop_sneaking',jumpBoost:0});
  console.log('after abilities',bars.slice(-6));
  assert.ok(bars.some(x=>(x.match(/\d+s/g)||[]).length>=2),'two independent countdowns visible');
  // Straight-up right-click air. No block interaction is used in this regression.
  await bot.equip(swords[0],'hand');await sleep(400);
  await bot.look(0,Math.PI/2,true);await sleep(250);
  bot.setControlState('sneak',true);
  bot._client.write('player_input',{inputs:{shift:true}});
  bot._client.write('entity_action',{entityId:bot.entity.id,actionId:'start_sneaking',jumpBoost:0});
  await sleep(400);
  const before=bot.entity.position.clone();
  bot.activateItem();await sleep(1100);bot.deactivateItem();
  bot.setControlState('sneak',false);bot._client.write('entity_action',{entityId:bot.entity.id,actionId:'stop_sneaking',jumpBoost:0});
  console.log('DASH',before,bot.entity.position,'pitch',bot.entity.pitch,'bars',bars.slice(-5));
  assert.ok(bars.some(x=>/Dash\s*\d+s/.test(x)),'Dash starts at vertical pitch');
  assert.ok(Math.hypot(bot.entity.position.x-before.x,bot.entity.position.z-before.z)>.25,'Dash moves horizontally');
  bot.chat('/sw give SkiesTester flame');
  await until(()=>boss.size===0&&bars.at(-1)?.includes('Flame'),'five weapons remain on action bar in legacy auto mode');
  bot.chat('/cw hud actionbar');
  await until(()=>boss.size===0&&bars.at(-1)?.includes('Flame'),'old boss bars removed when switching mode');
  assert.ok(bars.at(-1).includes('Flame'),'explicit actionbar still shows fifth weapon');
  bot.chat('/cw hud bossbar');
  await until(()=>boss.size>=2,'manual bossbar fallback');
  bot.chat('/cw hud auto');await until(()=>boss.size===0&&bars.at(-1)?.includes('Flame'),'auto returns to action bar');
  // Test remaining no-target active swords with an actual right-click-air, not a command ability.
  for(const [id,label] of [['flame','Flame'],['lifesteal','Life'],['poison','Poison'],['teleport','Blink'],['axe','Axe']]){
   const oldSlots=new Set(bot.inventory.items().map(i=>i.slot));
   bot.chat('/sw give SkiesTester '+id);
   await until(()=>bot.inventory.items().some(i=>!oldSlots.has(i.slot)),'grant '+id);
   const item=bot.inventory.items().find(i=>!oldSlots.has(i.slot));
   await activate(item);
   await until(()=>new RegExp(label+'\\s*\\d+s').test(bars.at(-1)||''),'air activation '+id);
   bot.setControlState('sneak',false);bot._client.write('entity_action',{entityId:bot.entity.id,actionId:'stop_sneaking',jumpBoost:0});
   console.log('ABILITY PASS',id);
  }
  // Ensure no implicit bossbar fallback even with more than five weapons.
  assert.equal(boss.size,0);
    // Check real inventory opening rather than merely accepting commands.
  for(const name of ['collection','mastery','stats','leaderboard','cosmetics','shop']){
   bot.chat('/sw '+name);
   await until(()=>bot.currentWindow,'inventory opened for '+name);
   console.log('MENU',name,bot.currentWindow.id,bot.currentWindow.slots.length);
   await until(()=>bot.currentWindow?.slots[0]?.name==='purple_stained_glass_pane','purple frame '+name);
   if(name==='shop'){
    await bot.clickWindow(10,0,0);await until(()=>bot.currentWindow?.slots[11]?.name==='lime_concrete','purchase confirmation opens');
    await until(()=>bot.currentWindow?.slots[0]?.name==='purple_stained_glass_pane','purple confirmation frame');
    assert.equal(bot.currentWindow.slots[11]?.name,'lime_concrete','purchase confirmation');
    await bot.clickWindow(15,0,0);await until(()=>bot.currentWindow?.slots.length===90,'back to shop');
    await until(()=>bot.currentWindow?.slots[0]?.name==='purple_stained_glass_pane','back to shop');
   }
   bot.closeWindow(bot.currentWindow);
   await until(()=>!bot.currentWindow,"inventory closes");await sleep(250);
  }
  // Exercise item-currency purchase through the confirmation window.
  const swordCount=()=>bot.inventory.items().filter(i=>i.name==='netherite_sword').length;
  const initial=swordCount();
  bot.chat('/give SkiesTester diamond 64');
  await until(()=>bot.inventory.items().some(i=>i.name==='diamond'&&i.count===64),'test currency delivered');
  bot.chat('/sw shop');await until(()=>bot.currentWindow?.slots[10]?.name==='netherite_sword','shop opens for purchase');
  await bot.clickWindow(10,0,0);await until(()=>bot.currentWindow?.slots[11]?.name==='lime_concrete','confirm window for purchase');
  await bot.clickWindow(11,0,0);await until(()=>bot.currentWindow?.slots.length===90,'shop returns after purchase');
  bot.closeWindow(bot.currentWindow);await until(()=>!bot.currentWindow,'shop closes');
  await until(()=>swordCount()===initial+1,'exactly one weapon granted');
  assert.equal(bot.inventory.items().filter(i=>i.name==='diamond').reduce((n,i)=>n+i.count,0),0,'exactly 64 diamonds charged');
  console.log('PURCHASE PASS');
  bot.chat('/sw xp SkiesTester speed 100');
  await sleep(800);
  bot.chat('/clear SkiesTester');
  await until(()=>boss.size===0&&bars.at(-1)==='','HUD disappears when no custom items remain');
  console.log('SMOKE PASS',port);clearTimeout(timer);bot.quit();process.exit(0);
 }catch(e){console.error('SMOKE FAIL',e);clearTimeout(timer);bot.quit();process.exit(1);}
});
