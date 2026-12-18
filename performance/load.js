import http from 'k6/http';
import { check, sleep } from 'k6';
const base=__ENV.FINOVA_API_URL || 'http://localhost:8080/api/v1';
if (!/^http:\/\/(localhost|127\.0\.0\.1):\d+\/api\/v1$/.test(base)) throw new Error('Local synthetic environment only');
const profiles={smoke:{vus:1,duration:'10s'},load:{vus:10,duration:'30s'},stress:{stages:[{duration:'15s',target:10},{duration:'20s',target:30},{duration:'15s',target:0}]}};
const profile=__ENV.PROFILE || 'smoke';
if (!profiles[profile]) throw new Error('Unknown PROFILE');
export const options={...profiles[profile],thresholds:{http_req_failed:['rate<0.01'],http_req_duration:['p(95)<500'],checks:['rate>0.99']}};
export default function(){const r=http.get(`${base}/system/status`,{tags:{name:'system_status'}});check(r,{'HTTP 200':x=>x.status===200,'running':x=>{try{return x.json('data.status')==='RUNNING' && x.json('success')===true;}catch{return false;}}});sleep(0.2);}
