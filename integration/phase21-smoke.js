const mineflayer=require('mineflayer');
const assert=require('node:assert/strict');
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const port=+process.argv[2];
let bars=[];
const bot=mineflayer.createBot({host:'127.0.0.1',port,username:'SkiesTester',version:'1.21.4',auth:'offline'});
bot.on('message',(msg,pos)=>{console.log(pos,msg.toString());if(pos==='game_info')bars.push(msg.toString());});
const nbt=require('prismarine-nbt');
function flatten(node){if(typeof node==='string')return node;if(Array.isArray(node))return node.map(flatten).join('');if(!node)return '';return (node.text||'')+flatten(node.extra);}
bot._client.on('action_bar',packet=>{
 const value=flatten(nbt.simplify(packet.text));
 bars.push(value);
 if(bars.length===1||bars.at(-2)!==value)console.log('BAR',value);
});
bot.on('kicked',r=>console.log('KICK',r));
bot.on('error',e=>console.error(e));
const timer=setTimeout(()=>{console.log('TIMEOUT');process.exit(1)},70000);
bot.once('spawn',async()=>{
 try{
  await sleep(2500);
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
   const floor=bot.blockAt(bot.entity.position.offset(0,-1,0));
   if(floor&&floor.name!=='air'){
    await bot.lookAt(floor.position.offset(.5,1,.5),true);
    await bot.activateBlock(floor);
   }
   bot.activateItem();await sleep(1500);bot.deactivateItem();
  }
  await activate(swords[2]);await activate(swords[3]);bot.setControlState('sneak',false);bot._client.write('entity_action',{entityId:bot.entity.id,actionId:'stop_sneaking',jumpBoost:0});
  console.log('after abilities',bars.slice(-6));
  assert.ok(bars.some(x=>(x.match(/\d+s/g)||[]).length>=2),'two independent countdowns visible');
  // Check real inventory opening rather than merely accepting commands.
  for(const name of ['collection','mastery','stats','leaderboard','cosmetics','shop']){
   bot.chat('/sw '+name);
   await sleep(800);
   assert.ok(bot.currentWindow,'inventory opened for '+name);
   console.log('MENU',name,bot.currentWindow.id,bot.currentWindow.slots.length);
   bot.closeWindow(bot.currentWindow);
   await sleep(250);
  }
  bot.chat('/sw xp SkiesTester speed 100');
  await sleep(800);
  console.log('SMOKE PASS',port);clearTimeout(timer);bot.quit();process.exit(0);
 }catch(e){console.error('SMOKE FAIL',e);clearTimeout(timer);bot.quit();process.exit(1);}
});
