const $=(s,c=document)=>c.querySelector(s);
const $$=(s,c=document)=>[...c.querySelectorAll(s)];
let token=localStorage.getItem('lf_token'),role=localStorage.getItem('lf_role'),profile=JSON.parse(localStorage.getItem('lf_profile')||'null');
let currentPage='dashboard', reportData={type:'',id:null};
let reportCache={lost:[],found:[]};

async function api(path,options={}){
  const headers={'Content-Type':'application/json',...(options.headers||{})};
  if(token)headers.Authorization='Bearer '+token;
  const res=await fetch('/api'+path,{...options,headers});
  const text=await res.text();
  let data={};
  try{data=text?JSON.parse(text):{}}catch(e){data={error:text||'Unexpected server response'}}
  if(!res.ok)throw new Error(data.error||'Request failed');
  return data;
}
function toast(message,type='success'){
  const el=$('#toast');el.textContent=message;el.className='toast show '+type;
  clearTimeout(toast.timer);toast.timer=setTimeout(()=>el.className='toast',3000);
}
function esc(s=''){return String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#039;'}[c]))}
function setAuth(){
  $('#authView').classList.toggle('hidden',!!token);
  $('#appView').classList.toggle('hidden',!token);
  if(!token)return;
  $('#studentNav').classList.toggle('hidden',role==='admin');
  $('#adminNav').classList.toggle('hidden',role!=='admin');
  $('#profileName').textContent=profile?.name||'User';
  $('#profileRole').textContent=role==='admin'?'ADMINISTRATOR':'STUDENT';
  $('#avatar').textContent=(profile?.name||'U')[0].toUpper();
  currentPage=role==='admin'?'admin-dashboard':'dashboard';
  navigate(currentPage);
}
$$('.auth-tab').forEach(b=>b.onclick=()=>{
  $$('.auth-tab').forEach(x=>x.classList.remove('active'));b.classList.add('active');
  $$('.auth-form').forEach(x=>x.classList.add('hidden'));
  $('#'+({login:'login',register:'register',admin:'admin'}[b.dataset.auth]+'Form')).classList.remove('hidden');
});
$('#loginForm').onsubmit=async e=>{
  e.preventDefault();const b=Object.fromEntries(new FormData(e.target));
  try{const d=await api('/auth/login',{method:'POST',body:JSON.stringify(b)});saveSession(d);toast('Signed in successfully')}catch(x){toast(x.message,'error')}
};
$('#registerForm').onsubmit=async e=>{
  e.preventDefault();const b=Object.fromEntries(new FormData(e.target));
  try{await api('/auth/register',{method:'POST',body:JSON.stringify(b)});toast('Account created. Please sign in.');e.target.reset();$$('.auth-tab')[0].click()}catch(x){toast(x.message,'error')}
};
$('#adminForm').onsubmit=async e=>{
  e.preventDefault();const b=Object.fromEntries(new FormData(e.target));
  try{const d=await api('/auth/admin-login',{method:'POST',body:JSON.stringify(b)});saveSession(d);toast('Admin signed in')}catch(x){toast(x.message,'error')}
};
function saveSession(d){
  token=d.token;role=d.role;profile={name:d.name,id:d.id};
  localStorage.setItem('lf_token',token);localStorage.setItem('lf_role',role);localStorage.setItem('lf_profile',JSON.stringify(profile));
  setAuth();
}
$('#logoutBtn').onclick=async()=>{try{await api('/auth/logout',{method:'POST',body:'{}'})}catch(e){} token=null;role=null;profile=null;localStorage.clear();setAuth()};

$$('.nav-item').forEach(b=>b.onclick=()=>navigate(b.dataset.page));
$('#menuBtn').onclick=()=>$('.sidebar').classList.toggle('open');
function navigate(page){
  currentPage=page;$$('.nav-item').forEach(b=>b.classList.toggle('active',b.dataset.page===page));
  $('.sidebar').classList.remove('open');
  const titles={dashboard:'Dashboard',browse:'Browse Found Items',lost:'Lost Reports',found:'Found Reports',claims:'My Claims','admin-dashboard':'Admin Dashboard',students:'Student Directory','admin-lost':'Lost Reports','admin-found':'Found Reports','admin-claims':'Claims'};
  $('#pageTitle').textContent=titles[page];$('#pageKicker').textContent=role==='admin'?'Admin portal':'Student portal';
  if(page==='dashboard')loadStudentDashboard();
  if(page==='browse')loadBrowse();
  if(page==='lost')loadLost();
  if(page==='found')loadFound();
  if(page==='claims')loadClaims(false);
  if(page==='admin-dashboard')loadAdminDashboard();
  if(page==='students')loadStudents();
  if(page==='admin-lost')loadAdminLost();
  if(page==='admin-found')loadAdminFound();
  if(page==='admin-claims')loadClaims(true);
}

async function loadStudentDashboard(){
  try{const d=await api('/dashboard');$('#content').innerHTML=`
    <div class="stats">${stat(d.lost,'Lost Reports','!')}${stat(d.found,'Found Reports','+')}${stat(d.claims,'My Claims','✓')}${stat(d.pending,'Pending Claims','◷')}</div>
    <div class="toolbar"><h3>Quick actions</h3></div>
    <div class="grid">
      ${actionCard('Report lost item','Create a report for an item you have lost','lost','Report lost')}
      ${actionCard('Report found item','Help return an item you found','found','Report found')}
      ${actionCard('Browse items','Search available found items','browse','Browse')}
    </div>`}catch(e){toast(e.message,'error')}
}
function stat(n,label,icon){return `<div class="stat"><em>${icon}</em><span>${label}</span><b>${n}</b></div>`}
function actionCard(title,copy,page,button){return `<div class="card"><div class="card-body"><h3>${title}</h3><p>${copy}</p><button class="primary" onclick="navigate('${page}')">${button}</button></div></div>`}
async function loadAdminDashboard(){
  try{const d=await api('/dashboard');$('#content').innerHTML=`<div class="stats">${stat(d.students,'Students','◎')}${stat(d.lost,'Lost Reports','!')}${stat(d.found,'Found Reports','+')}${stat(d.claims,'Claims','✓')}${stat(d.pending,'Pending Claims','◷')}</div><div class="toolbar"><h3>Management overview</h3></div><div class="card"><div class="card-body"><p>Use the navigation to review student records, validate reports and approve or reject claims.</p></div></div>`}catch(e){toast(e.message,'error')}
}

async function loadBrowse(){
  $('#content').innerHTML=`<div class="toolbar"><h3>Available found items</h3><div class="filters"><input id="searchFound" placeholder="Search item..."><select id="categoryFound"><option value="">All categories</option><option>Electronics</option><option>Books</option><option>Cards & ID</option><option>Clothing</option><option>Bags</option><option>Keys</option><option>Jewelry</option><option>Other</option></select></div></div><div id="foundGrid" class="grid"></div>`;
  async function render(){const q=$('#searchFound').value;const c=$('#categoryFound').value;const rows=await api('/items?q='+encodeURIComponent(q)+'&category='+encodeURIComponent(c));$('#foundGrid').innerHTML=rows.length?rows.map(foundCard).join(''):`<div class="empty">No found items match your search.</div>`}
  $('#searchFound').oninput=render;$('#categoryFound').onchange=render;render();
}
function foundCard(r){
  return `<article class="card"><div class="item-image">${r.photo_url?`<img src="${esc(r.photo_url)}" alt="">`:'◎'}</div><div class="card-body"><div class="card-top"><h3>${esc(r.item_name)}</h3><span class="badge">${esc(r.category)}</span></div><p>${esc(r.description||'')}</p><div class="meta"><span>📍 ${esc(r.location)}</span><span>${esc(r.found_date)}</span></div><div class="card-actions"><button class="primary" onclick="submitClaim(${r.found_report_id})">Submit claim</button></div></div></article>`;
}
async function submitClaim(id){try{await api('/claims',{method:'POST',body:JSON.stringify({foundReportId:id})});toast('Claim submitted successfully');navigate('claims')}catch(e){toast(e.message,'error')}}

async function loadLost(){await loadReports('lost')}
async function loadFound(){await loadReports('found')}
async function loadReports(type){
  const title=type==='lost'?'My lost reports':'My found reports';
  $('#content').innerHTML=`<div class="toolbar"><h3>${title}</h3><button class="primary" onclick="openReport('${type}')">+ Add report</button></div><div id="reportGrid" class="grid"></div>`;
  try{const rows=await api('/'+type);reportCache[type]=rows;$('#reportGrid').innerHTML=rows.length?rows.map(r=>reportCard(r,type)).join(''):`<div class="empty">No ${type} reports submitted yet.</div>`}catch(e){toast(e.message,'error')}
}
function reportCard(r,type){
  const id=r[type+'_report_id'],name=r.item_name,date=r[type+'_date'];
  return `<article class="card"><div class="item-image">${r.photo_url?`<img src="${esc(r.photo_url)}" alt="">`:'◎'}</div><div class="card-body"><div class="card-top"><h3>${esc(name)}</h3><span class="badge ${esc(r.status.toLower()).replace(' ','-')}">${esc(r.status)}</span></div><p>${esc(r.description||'')}</p><div class="meta"><span>${esc(r.category)}</span><span>📍 ${esc(r.location)}</span><span>${esc(date)}</span></div><div class="card-actions"><button class="small-btn" onclick="openReport('${type}',${id})">Edit</button><button class="small-btn danger" onclick="deleteReport('${type}',${id})">Delete</button></div></div></article>`;
}
function openReport(type,id=null){
  const r=id?reportCache[type].find(x=>x[type+'_report_id']===id):null;
  reportData={type,id:r?r[type+'_report_id']:null};
  $('#reportForm').reset();$('#reportForm [name="type"]').value=type;$('#reportForm [name="id"]').value=reportData.id||'';$('#imagePreview').classList.add('hidden');
  $('#dialogTitle').textContent=r?'Update report':(type==='lost'?'Report lost item':'Report found item');
  $('#dialogKicker').textContent=type==='lost'?'Lost item':'Found item';
  $('#dateLabel').childNodes[0].textContent=type==='lost'?'Lost date':'Found date';
  $('#dateLabel input').name=type==='lost'?'lostDate':'foundDate';
  if(r){$('#reportForm [name="itemName"]').value=r.item_name;$('#reportForm [name="category"]').value=r.category;$('#reportForm [name="description"]').value=r.description||'';$('#reportForm [name="date"]').value=r[type+'_date'];$('#reportForm [name="location"]').value=r.location;if(r.photo_url){$('#imagePreview').classList.remove('hidden');$('#imagePreview').innerHTML=`<img src="${esc(r.photo_url)}">`}}
  $('#reportDialog').showModal();
}
$('#closeDialog').onclick=()=>$('#reportDialog').close();$('#cancelDialog').onclick=()=>$('#reportDialog').close();
$('#reportForm [name="image"]').onchange=e=>{const f=e.target.files[0];if(!f)return;if(f.size>1200000){toast('Please choose an image under 1 MB','error');e.target.value='';return}const r=new FileReader;r.onload=()=>{$('#imagePreview').classList.remove('hidden');$('#imagePreview').innerHTML=`<img src="${esc(r.result)}">`;e.target.dataset.data=r.result};r.readAsDataURL(f)};
$('#reportForm').onsubmit=async e=>{
  e.preventDefault();const fd=new FormData(e.target),type=fd.get('type'),id=fd.get('id');
  const b={itemName:fd.get('itemName'),category:fd.get('category'),description:fd.get('description'),location:fd.get('location'),image:e.target.querySelector('[name=image]').dataset.data||($('#imagePreview img')?.src||'')};
  b[type+'Date']=fd.get('date');
  try{await api('/'+type+(id?'/'+id:''),{method:id?'PUT':'POST',body:JSON.stringify(b)});toast(id?'Report updated':'Report submitted');$('#reportDialog').close();delete e.target.querySelector('[name=image]').dataset.data;type==='lost'?loadLost():loadFound()}catch(x){toast(x.message,'error')}
};
async function deleteReport(type,id){if(!confirm('Delete this report?'))return;try{await api('/'+type+'/'+id,{method:'DELETE'});toast('Report deleted');type==='lost'?loadLost():loadFound()}catch(e){toast(e.message,'error')}}

async function loadClaims(admin){
  $('#content').innerHTML=`<div class="toolbar"><h3>${admin?'Student claims':'My claims'}</h3></div><div class="table-wrap"><table class="data-table"><thead><tr><th>ID</th>${admin?'<th>Student</th>':''}<th>Item</th><th>Date</th><th>Claim status</th>${admin?'<th>Action</th>':''}</tr></thead><tbody id="claimsBody"></tbody></table></div>`;
  try{const rows=await api('/claims');$('#claimsBody').innerHTML=rows.length?rows.map(r=>`<tr><td>#${r.claim_id}</td>${admin?`<td><b>${esc(r.student_name||'')}</b><br><small>${esc(r.usn||'')}</small></td>`:''}<td><b>${esc(r.item_name)}</b><br><small>${esc(r.category)}</small></td><td>${esc(r.claim_date)}</td><td><span class="badge ${esc(r.claim_status).toLower()}">${esc(r.claim_status)}</span></td>${admin?`<td>${r.claim_status==='Pending'?`<div class="table-actions"><button class="small-btn" onclick="setClaim(${r.claim_id},'Approved')">Approve</button><button class="small-btn danger" onclick="setClaim(${r.claim_id},'Rejected')">Reject</button></div>`:'—'}</td>`:''}</tr>`).join(''):`<tr><td colspan="${admin?6:5}">No claims found</td></tr>`}catch(e){toast(e.message,'error')}
}
async function setClaim(id,status){try{await api('/claims/'+id+'/status',{method:'PUT',body:JSON.stringify({status})});toast('Claim '+status.toLower());loadClaims(true)}catch(e){toast(e.message,'error')}}

async function loadStudents(){
  $('#content').innerHTML=`<div class="toolbar"><h3>Registered students</h3></div><div class="table-wrap"><table class="data-table"><thead><tr><th>ID</th><th>USN</th><th>Name</th><th>Email</th><th>Phone</th></tr></thead><tbody id="studentBody"></tbody></table></div>`;
  try{const rows=await api('/admin/students');$('#studentBody').innerHTML=rows.length?rows.map(r=>`<tr><td>${r.student_id}</td><td>${esc(r.usn)}</td><td><b>${esc(r.name)}</b></td><td>${esc(r.email)}</td><td>${esc(r.phone||'—')}</td></tr>`).join(''):'<tr><td colspan="5">No students registered</td></tr>'}catch(e){toast(e.message,'error')}
}
async function loadAdminLost(){await adminReports('lost')}
async function loadAdminFound(){await adminReports('found')}
async function adminReports(type){
  const lost=type==='lost';
  $('#content').innerHTML=`<div class="toolbar"><h3>${lost?'Lost reports':'Found reports'}</h3></div><div class="table-wrap"><table class="data-table"><thead><tr><th>ID</th><th>Item</th><th>Student</th><th>${lost?'Lost':'Found'} date</th><th>Location</th><th>Status</th><th>Manage</th></tr></thead><tbody id="adminReportBody"></tbody></table></div>`;
  try{const rows=await api('/admin/'+type);const statuses=lost?['Pending','Searching','Matched','Returned','Closed']:['Available','Reserved','Claimed','Closed'];
    $('#adminReportBody').innerHTML=rows.length?rows.map(r=>{const id=r[type+'_report_id'];return `<tr><td>#${id}</td><td><b>${esc(r.item_name)}</b><br><small>${esc(r.category)}</small></td><td>${esc(r.name)}<br><small>${esc(r.usn)}</small></td><td>${esc(r[type+'_date'])}</td><td>${esc(r.location)}</td><td><span class="badge ${esc(r.status).toLower()}">${esc(r.status)}</span></td><td><div class="table-actions"><select class="status-select" onchange="setReportStatus('${type}',${id},this.value)">${statuses.map(s=>`<option ${r.status===s?'selected':''}>${s}</option>`).join('')}</select><button class="small-btn danger" onclick="deleteAdminReport('${type}',${id})">Delete</button></div></td></tr>`}).join(''):'<tr><td colspan="7">No reports found</td></tr>'}catch(e){toast(e.message,'error')}
}
async function setReportStatus(type,id,status){try{await api('/admin/'+type+'/'+id+'/status',{method:'PUT',body:JSON.stringify({status})});toast('Status updated');type==='lost'?loadAdminLost():loadAdminFound()}catch(e){toast(e.message,'error')}}
async function deleteAdminReport(type,id){if(!confirm('Delete this report?'))return;try{await api('/admin/'+type+'/'+id,{method:'DELETE'});toast('Report deleted');type==='lost'?loadAdminLost():loadAdminFound()}catch(e){toast(e.message,'error')}}

setAuth();
