import {test as base, expect, APIRequestContext, APIResponse} from '@playwright/test';
import {randomUUID} from 'node:crypto';
export const apiUrl=process.env.FINOVA_API_URL || 'http://localhost:8080/api/v1';
export const headers=(token:string)=>({Authorization:`Bearer ${token}`});
export async function data<T>(r:APIResponse,status=200):Promise<T>{expect(r.status(),r.url()).toBe(status);const body=await r.json();expect(body.success).toBe(true);return body.data as T;}
export type Customer={email:string;password:string;token:string;id:string;checking:string;savings:string};
type Auth={accessToken:string;user:{customerId:string}};
export async function createCustomer(api:APIRequestContext,banker:string):Promise<Customer>{
 const email=`e2e-${randomUUID()}@example.test`,password=`Test!${randomUUID()}`;
 const auth=await data<Auth>(await api.post(`${apiUrl}/auth/register`,{data:{firstName:'Automation',lastName:'Synthetic',email,password,phoneNumber:'+14695550123',dateOfBirth:'1990-01-01'}}),201);
 const open=async(accountType:string)=>(await data<{id:string}>(await api.post(`${apiUrl}/accounts`,{headers:headers(banker),data:{customerId:auth.user.customerId,accountType}}),201)).id;
 return {email,password,token:auth.accessToken,id:auth.user.customerId,checking:await open('CHECKING'),savings:await open('SAVINGS')};
}
export const test=base.extend<{banker:string;customer:Customer}>({banker:async({request},use)=>{const email=process.env.FINOVA_BANKER_EMAIL,password=process.env.FINOVA_BANKER_PASSWORD;if(!email||!password)throw new Error('Set banker credentials in automation/.env');const auth=await data<Auth>(await request.post(`${apiUrl}/auth/login`,{data:{email,password}}));await use(auth.accessToken);},customer:async({request,banker},use)=>{await use(await createCustomer(request,banker));}});
export async function deposit(api:APIRequestContext,c:Customer,amount:number,key=randomUUID()){return api.post(`${apiUrl}/transactions/deposit`,{headers:{...headers(c.token),'Idempotency-Key':key},data:{accountId:c.checking,amount}});}
export async function balance(api:APIRequestContext,c:Customer,id=c.checking){return Number((await data<{balance:number}>(await api.get(`${apiUrl}/accounts/${id}/balance`,{headers:headers(c.token)}))).balance);}
export {expect};
