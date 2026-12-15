import { describe, it, expect, vi } from 'vitest'
import { AxiosError } from 'axios'
import { api, apiError } from '@/api/client'
import { login, registerCustomer } from '@/features/auth/auth-api'
import { getProfile, changePassword } from '@/features/auth/profile-api'
import { getAccounts } from '@/features/accounts/accounts-api'
import { moveMoney, history, type Kind } from '@/features/transactions/transactions-api'
import { getStatement } from '@/features/statements/statements-api'
const headers = { Authorization: 'Bearer token' }
const signal = new AbortController().signal
const values = { firstName:'Test', lastName:'User', email:'test@example.com', phoneNumber:'+14695550123', dateOfBirth:'1990-01-01', password:'Password12345', confirmPassword:'Password12345' }
describe('API request contracts', () => {
  it('posts login credentials', async () => {
    const post = vi.spyOn(api,'post').mockResolvedValue({data:{data:{accessToken:'token'}}})
    const body = {email:values.email,password:values.password}
    expect(await login(body)).toEqual({accessToken:'token'})
    expect(post).toHaveBeenCalledWith('/auth/login',body)
  })
  it('omits confirmation password from registration', async () => {
    const post = vi.spyOn(api,'post').mockResolvedValue({data:{data:{}}})
    await registerCustomer(values)
    expect(post).toHaveBeenCalledWith('/auth/register',{firstName:values.firstName,lastName:values.lastName,email:values.email,phoneNumber:values.phoneNumber,dateOfBirth:values.dateOfBirth,password:values.password})
  })
  it('requests paginated accounts', async () => {
    const data = {content:[],last:true,totalPages:0,totalElements:0}
    const get = vi.spyOn(api,'get').mockResolvedValue({data:{data}})
    expect(await getAccounts('c','token',2,signal)).toEqual(data)
    expect(get).toHaveBeenCalledWith('/accounts/customer/c',{params:{page:2,size:20},headers,signal})
  })
  it.each([['DEPOSIT','deposit'],['WITHDRAWAL','withdraw'],['TRANSFER','transfer']] as const)('constructs %s request', async (kind:Kind, endpoint) => {
    const post = vi.spyOn(api,'post').mockResolvedValue({data:{data:{referenceNumber:'TX1'}}})
    expect(await moveMoney({kind,accountId:'a',destinationAccountId:'b',amount:'10.25',description:''},'key','token')).toEqual({referenceNumber:'TX1'})
    expect(post).toHaveBeenCalledWith(`/transactions/${endpoint}`,{amount:'10.25',description:null,...(kind==='TRANSFER'?{sourceAccountId:'a',destinationAccountId:'b'}:{accountId:'a'})},{headers:{...headers,'Idempotency-Key':'key'}})
  })
  it.each(['','DEPOSIT'])('constructs history filter %s',async kind=>{
    const get=vi.spyOn(api,'get').mockResolvedValue({data:{data:{content:[]}}})
    await history('a',kind,1,'token',signal)
    expect(get).toHaveBeenCalledWith('/transactions/account/a',{params:{page:1,size:20,...(kind?{transactionType:kind}:{})},headers,signal})
  })
  it('requests statement dates',async()=>{
    const get=vi.spyOn(api,'get').mockResolvedValue({data:{data:{}}})
    await getStatement('a','start','end','token',signal)
    expect(get).toHaveBeenCalledWith('/transactions/account/a/statement',{params:{startDate:'start',endDate:'end'},headers,signal})
  })
  it('loads linked customer profile',async()=>{
    const user={customerId:'c',roles:['CUSTOMER']},customer={firstName:'Test'}
    const get=vi.spyOn(api,'get').mockResolvedValueOnce({data:{data:user}}).mockResolvedValueOnce({data:{data:customer}})
    expect(await getProfile('token',signal)).toEqual({user,customer})
    expect(get).toHaveBeenNthCalledWith(2,'/customers/c',{headers,signal})
  })
  it('does not load customer profile for staff',async()=>{
    const user={customerId:'c',roles:['BANKER']}
    const get=vi.spyOn(api,'get').mockResolvedValue({data:{data:user}})
    expect(await getProfile('token',signal)).toEqual({user,customer:null})
    expect(get).toHaveBeenCalledTimes(1)
  })
  it('posts password change',async()=>{
    const post=vi.spyOn(api,'post').mockResolvedValue({data:{}})
    await changePassword('token','old','new')
    expect(post).toHaveBeenCalledWith('/auth/change-password',{currentPassword:'old',newPassword:'new'},{headers})
  })
  it('preserves server errors and provides fallback messages',()=>{
    const error=new AxiosError('failed')
    Object.assign(error,{response:{data:{message:'Denied'}}})
    expect(apiError(error)).toBe('Denied')
    expect(apiError(new AxiosError('offline'))).toContain('Unable to reach')
    expect(apiError(new Error('unexpected'))).toContain('Something went wrong')
  })
})
