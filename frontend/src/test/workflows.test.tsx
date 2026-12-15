import { it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, within, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Routes, Route } from 'react-router-dom'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { AuthContext, type Session } from '@/features/auth/session'
import { api } from '@/api/client'
import { getAccounts, type Account } from '@/features/accounts/accounts-api'
import { moveMoney, history } from '@/features/transactions/transactions-api'
import { getStatement } from '@/features/statements/statements-api'
import { registerCustomer } from '@/features/auth/auth-api'
import { getProfile, changePassword } from '@/features/auth/profile-api'
import { RegisterPage } from '@/pages/auth/RegisterPage'
import { StaffPage, StaffOverview } from '@/pages/staff/StaffPage'
import { TransactionsPage } from '@/pages/customer/TransactionsPage'
import { StatementsPage } from '@/pages/customer/StatementsPage'
import { ProfilePage } from '@/pages/ProfilePage'
import App from '@/App'
vi.mock('@/features/accounts/accounts-api')
vi.mock('@/features/transactions/transactions-api')
vi.mock('@/features/statements/statements-api')
vi.mock('@/features/auth/auth-api')
vi.mock('@/features/auth/profile-api')
const session:Session={accessToken:'token',refreshToken:'refresh',tokenType:'Bearer',expiresIn:900,user:{id:'u',customerId:'c',email:'test@example.com',roles:['CUSTOMER'],enabled:true,createdAt:'2026-01-01T00:00:00Z'}}
const staff:Session={...session,user:{...session.user,roles:['BANKER']}}
const account:Account & {version:number}={id:'a',customerId:'c',accountNumber:'100000000001',accountType:'CHECKING',balance:500,currency:'USD',status:'ACTIVE',updatedAt:'2026-01-01T00:00:00Z',version:2}
const savings:Account={...account,id:'b',accountNumber:'100000000002',accountType:'SAVINGS'}
const signIn=vi.fn(),signOut=vi.fn(async()=>{})
function mount(node:ReactNode,current:Session|null=session){return render(<QueryClientProvider client={new QueryClient({defaultOptions:{queries:{retry:false,gcTime:0}}})}><AuthContext.Provider value={{session:current,signIn,signOut}}><MemoryRouter>{node}</MemoryRouter></AuthContext.Provider></QueryClientProvider>)}
beforeEach(()=>{vi.resetAllMocks();vi.mocked(getAccounts).mockResolvedValue({content:[account,savings],last:true,totalPages:1,totalElements:2});vi.mocked(history).mockResolvedValue({content:[],last:true,totalPages:0});vi.mocked(getProfile).mockResolvedValue({user:session.user,customer:null})})
it('registers a customer and navigates',async()=>{
  vi.mocked(registerCustomer).mockResolvedValue(session)
  mount(<Routes><Route path="/" element={<RegisterPage/>}/><Route path="/dashboard" element={<h1>Registered</h1>}/></Routes>,null)
  for(const [label,value] of Object.entries({'First name':'Test','Last name':'User','Email address':'test@example.com','Phone number':'+14695550123','Date of birth':'1990-01-01','Password (at least 12 characters)':'Password12345','Confirm password':'Password12345'})) fireEvent.change(screen.getByLabelText(label,{exact:true}),{target:{value}})
  await userEvent.click(screen.getByRole('button',{name:'Create account'}))
  expect(await screen.findByText('Registered')).toBeInTheDocument();expect(signIn).toHaveBeenCalledWith(session)
})
it('shows registration validation',async()=>{mount(<RegisterPage/>,null);await userEvent.click(screen.getByRole('button',{name:'Create account'}));expect(await screen.findByText('Enter your first name')).toBeInTheDocument();expect(registerCustomer).not.toHaveBeenCalled()})
it.each(['DEPOSIT','WITHDRAWAL','TRANSFER'] as const)('submits %s',async kind=>{
  vi.mocked(moveMoney).mockResolvedValue({referenceNumber:'TX1'});mount(<TransactionsPage/>);await screen.findAllByRole('option',{name:/CHECKING/});const form=screen.getByRole('button',{name:'Submit transaction'}).closest('form')!;const fields=within(form)
  fireEvent.change(fields.getByLabelText('Operation'),{target:{value:kind}});fireEvent.change(fields.getByLabelText(kind==='TRANSFER'?'From account':'Account',{exact:true}),{target:{value:'a'}})
  if(kind==='TRANSFER')fireEvent.change(fields.getByLabelText('To account'),{target:{value:'b'}})
  fireEvent.change(fields.getByLabelText('Amount (USD)'),{target:{value:'10.25'}});await userEvent.click(fields.getByRole('button',{name:'Submit transaction'}))
  await waitFor(()=>expect(moveMoney).toHaveBeenCalledWith({kind,accountId:'a',destinationAccountId:kind==='TRANSFER'?'b':'',amount:'10.25',description:''},expect.any(String),'token'))
  await waitFor(()=>expect(fields.getByLabelText('Amount (USD)')).toHaveValue(''))
})
it('retries an uncertain transaction with the same key',async()=>{
  vi.mocked(moveMoney).mockRejectedValueOnce(new Error('offline')).mockResolvedValueOnce({referenceNumber:'TX1'});mount(<TransactionsPage/>);await screen.findAllByRole('option',{name:/CHECKING/});const fields=within(screen.getByRole('button',{name:'Submit transaction'}).closest('form')!);fireEvent.change(fields.getByLabelText('Account',{exact:true}),{target:{value:'a'}});fireEvent.change(fields.getByLabelText('Amount (USD)'),{target:{value:'10'}});await userEvent.click(fields.getByRole('button',{name:'Submit transaction'}));await userEvent.click(await fields.findByRole('button',{name:'Retry same transaction'}));await waitFor(()=>expect(moveMoney).toHaveBeenCalledTimes(2));expect(vi.mocked(moveMoney).mock.calls[1]).toEqual(vi.mocked(moveMoney).mock.calls[0]);await waitFor(()=>expect(fields.getByLabelText('Amount (USD)')).toHaveValue(''))
})
it('generates statement with exclusive UTC end date',async()=>{
  vi.mocked(getStatement).mockResolvedValue({accountId:'a',accountNumber:account.accountNumber,currency:'USD',startDate:'2026-01-01T00:00:00.000Z',endDate:'2026-02-01T00:00:00.000Z',openingBalance:500,closingBalance:510,totalCredits:10,totalDebits:0,transactionCount:0,entries:[],generatedAt:'2026-02-01T00:00:00Z'});mount(<StatementsPage/>);await screen.findAllByRole('option',{name:/CHECKING/});fireEvent.change(screen.getByLabelText('Account',{exact:true}),{target:{value:'a'}});fireEvent.change(screen.getByLabelText('Start date (UTC)'),{target:{value:'2026-01-01'}});fireEvent.change(screen.getByLabelText('End date (inclusive, UTC)'),{target:{value:'2026-01-31'}});await userEvent.click(screen.getByRole('button',{name:'Generate statement'}));expect(await screen.findByText('$510.00')).toBeInTheDocument();expect(getStatement).toHaveBeenCalledWith('a','2026-01-01T00:00:00.000Z','2026-02-01T00:00:00.000Z','token',expect.anything());const print=vi.spyOn(window,'print').mockImplementation(()=>{});await userEvent.click(screen.getByRole('button',{name:'Print / PDF'}));expect(print).toHaveBeenCalled()
})
it('changes password and signs out',async()=>{vi.mocked(changePassword).mockResolvedValue(undefined);mount(<ProfilePage/>);fireEvent.change(screen.getByLabelText('Current password'),{target:{value:'OldPassword123'}});fireEvent.change(screen.getByLabelText('New password',{exact:true}),{target:{value:'NewPassword123'}});fireEvent.change(screen.getByLabelText('Confirm new password'),{target:{value:'NewPassword123'}});await userEvent.click(screen.getByRole('button',{name:'Change password'}));await waitFor(()=>expect(signOut).toHaveBeenCalled());expect(changePassword).toHaveBeenCalledWith('token','OldPassword123','NewPassword123')})
const customer={id:'c',firstName:'Test',lastName:'User',email:'test@example.com',status:'ACTIVE'}
it('staff searches, opens account, freezes account and views history',async()=>{
  const get=vi.spyOn(api,'get').mockResolvedValue({data:{data:{content:[customer],last:true}}});const post=vi.spyOn(api,'post').mockResolvedValue({data:{}});const patch=vi.spyOn(api,'patch').mockResolvedValue({data:{}});vi.spyOn(window,'confirm').mockReturnValue(true);mount(<StaffPage/>,staff);await screen.findByText('Test User');fireEvent.change(screen.getByLabelText('Search by last name'),{target:{value:'User'}});await userEvent.click(screen.getByRole('button',{name:'Search'}));await waitFor(()=>expect(get).toHaveBeenCalledWith('/customers/search',expect.objectContaining({params:{page:0,size:20,lastName:'User'}})));await userEvent.click(await screen.findByRole('button',{name:'Manage'}));await screen.findByText(/CHECKING ·/);fireEvent.change(screen.getByLabelText('Account type'),{target:{value:'SAVINGS'}});await userEvent.click(screen.getByRole('button',{name:'Open account'}));await waitFor(()=>expect(post).toHaveBeenCalledWith('/accounts',{customerId:'c',accountType:'SAVINGS'},{headers:{Authorization:'Bearer token'}}));const card=screen.getByText(/CHECKING ·/).parentElement!;expect(within(card).getByRole('button',{name:'Close'})).toBeDisabled();await userEvent.click(within(card).getByRole('button',{name:'Freeze'}));await waitFor(()=>expect(patch).toHaveBeenCalledWith('/accounts/a/status',{status:'FROZEN',version:2},{headers:{Authorization:'Bearer token'}}));await userEvent.click(within(card).getByRole('button',{name:'History'}));expect(await screen.findByText('No transactions.')).toBeInTheDocument();expect(history).toHaveBeenCalledWith('a','',0,'token',expect.anything())
})
it('redirects customer away from staff workspace',async()=>{mount(<Routes><Route path="/" element={<StaffPage/>}/><Route path="/dashboard" element={<p>Customer destination</p>}/></Routes>);expect(await screen.findByText('Customer destination')).toBeInTheDocument()})
it('redirects staff overview to workspace',async()=>{mount(<Routes><Route path="/" element={<StaffOverview/>}/><Route path="/staff" element={<p>Staff destination</p>}/></Routes>,staff);expect(await screen.findByText('Staff destination')).toBeInTheDocument()})
it('routes anonymous application visitor to login',async()=>{window.history.replaceState({},'','/transactions');try{render(<App/>);expect(await screen.findByRole('heading',{name:'Welcome back'})).toBeInTheDocument();expect(window.location.pathname).toBe('/login')}finally{window.history.replaceState({},'','/')}})
