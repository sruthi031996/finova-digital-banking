#!/usr/bin/env bash
set -eu
: "${FINOVA_BANKER_EMAIL:?}" "${FINOVA_BANKER_PASSWORD:?}"
node --input-type=module <<'JS'
const r=await fetch('http://localhost:8080/api/v1/auth/register',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({firstName:'CI',lastName:'Banker',email:process.env.FINOVA_BANKER_EMAIL,password:process.env.FINOVA_BANKER_PASSWORD,phoneNumber:'+14695550199',dateOfBirth:'1990-01-01'})});
if(r.status!==201) throw Error('Banker registration failed: '+r.status);
JS
docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U finova_user -d finova_db -v email="$FINOVA_BANKER_EMAIL" <<'SQL'
BEGIN;
INSERT INTO user_roles(user_id,role_id) SELECT u.id,r.id FROM users u CROSS JOIN roles r WHERE u.email=:'email' AND r.name='BANKER' ON CONFLICT DO NOTHING;
DELETE FROM user_roles WHERE user_id=(SELECT id FROM users WHERE email=:'email') AND role_id=(SELECT id FROM roles WHERE name='CUSTOMER');
COMMIT;
SQL
