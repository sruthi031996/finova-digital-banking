import { test } from 'node:test';
import assert from 'node:assert/strict';
import { PactV3, MatchersV3 } from '@pact-foundation/pact';
import path from 'node:path';
const {like,string}=MatchersV3;
test('Finova public status and anonymous access contracts',async()=>{
 const pact=new PactV3({consumer:'FinovaWeb',provider:'FinovaAPI',dir:path.resolve('pacts')});
 pact.uponReceiving('a public status request').withRequest({method:'GET',path:'/api/v1/system/status'}).willRespondWith({status:200,headers:{'Content-Type':'application/json'},body:{success:true,message:string('Finova backend is operational'),data:{application:'Finova Digital Banking',version:string('1.0.0'),status:'RUNNING'},timestamp:like('2026-01-01T00:00:00Z')}});
 pact.uponReceiving('an anonymous current user request').withRequest({method:'GET',path:'/api/v1/auth/me'}).willRespondWith({status:401,headers:{'Content-Type':'application/json'},body:{success:false,status:401,errorCode:'UNAUTHORIZED'}});
 await pact.executeTest(async server=>{const status=await fetch(`${server.url}/api/v1/system/status`);assert.equal(status.status,200);assert.equal((await status.json()).data.status,'RUNNING');const denied=await fetch(`${server.url}/api/v1/auth/me`);assert.equal(denied.status,401);assert.equal((await denied.json()).errorCode,'UNAUTHORIZED');});
});
