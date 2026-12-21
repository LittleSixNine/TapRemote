"""Generate a self-contained coverage table from the actual bundled catalog."""
from pathlib import Path
import csv,gzip,re,json
from collections import defaultdict

root=Path(__file__).resolve().parents[1]
aliases=dict(re.findall(r"^ +([a-z0-9]+) (\S+) [a-z]+$",next((root/"src").rglob("IrBrands.kt")).read_text(),re.M))
missing={'Huawei':'华为智慧屏','Honor':'荣耀智慧屏','Redmi':'红米','Coocaa':'酷开','OPPO':'OPPO','OnePlus':'一加','realme':'真我'}
models=defaultdict(list)
with gzip.open(root/'ir/catalog.gz','rt') as f:
    for _ in range(int(next(f))):next(f)
    groups=[[int(i) for i in next(f).strip().split(',')] for _ in range(int(next(f)))]
    for line in f:
        kind,brand,title,num=line.strip().split('\t')
        models[kind,brand].append([title,''.join(s for s,t in zip('＋－静电',groups[int(num)]) if t>=0)])
rows=[]
for row in list(csv.reader((root/'docs/IR-coverage.csv').open(encoding='utf-8-sig')))[1:]:
    cat,b=row[:2]
    numbers=list(map(int,row[2:]))
    assert len(models[cat,b])==numbers[2]
    rows.append([cat,b,aliases.get("".join(c for c in b.lower() if c.isalnum()),''),numbers,models[cat,b]])
for b,cn in missing.items():
    if not any(k=="电视" and n.lower()==b.lower() for k,n in models):rows.append(['电视',b,cn,[0]*16,[]])
out='''<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>TapRemote · 红外码库覆盖</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#f7f7f3;color:#192622;font:15px/1.6 system-ui,sans-serif}main{max-width:1150px;margin:36px auto;padding:0 18px}
h1{font-size:clamp(26px,4vw,40px);margin:0}p{max-width:920px;color:#42544f}small{font-weight:600;letter-spacing:.08em;color:#24674f}
section{border:1px solid #dcded7;border-radius:15px;background:white;overflow:auto;max-height:65vh}
table{width:100%;border-collapse:separate;border-spacing:0;font-variant-numeric:tabular-nums;font-size:14px}
th,td{padding:11px;text-align:right;white-space:nowrap;border-bottom:1px solid #eee}th{position:sticky;top:0;background:#1a3730;color:white;font-weight:500}
th:first-child,td:first-child{text-align:left}td:last-child{text-align:center}td span{background:#fff0dc;color:#884813;border-radius:9px;padding:3px 8px}
td span.ok{background:#e5f5e9;color:#205732}
summary{cursor:pointer;font-weight:600}details div{white-space:normal;overflow-wrap:anywhere;max-width:360px;margin-top:8px;color:#53605e}
input,select{font:inherit;border:1px solid #ccd3ce;border-radius:10px;padding:9px;background:white;min-width:120px;max-width:100%}nav{display:flex;gap:10px;flex-wrap:wrap}input{flex:1}#n{margin:16px 0;font-weight:600}
</style><main><small>TAPREMOTE　/　0.0.11</small><h1>红外遥控器覆盖情况</h1>
<p>本次净增为合入 NOXCIS 后增加的品牌内方案数。未收录的重点品牌另列。按品牌展开可查看源文件对应的型号和按键，＋、－、静、电分别代表音量加、音量减、静音和电源。</p>
<nav><select id="cat"><option>电视</option><option>回音壁</option><option>功放</option><option>音箱</option><option>通用电视遥控器</option></select><input id="q" placeholder="输入品牌或型号，如海信、Sony" aria-label="品牌或型号"><select id="status"><option>全部状态</option><option>未收录</option><option>无有效方案</option><option>缺音量对</option><option>无完整组</option><option>部分缺键</option><option>每组四键齐全</option></select></nav>
<div id="n"></div><section><table><thead><tr><th>品牌与型号</th><th>官方文件</th><th>社区文件</th><th>IRext</th><th>SmartIR</th><th>NOXCIS</th><th>协议生成</th><th>本次净增</th><th>去重组数</th><th>音量成对</th><th>静音</th><th>电源</th><th>四键齐全</th><th>状态</th></tr></thead><tbody id="results"></tbody></table></section>
<p>统计来自两个 Flipper 码库、IRext、SmartIR、NOXCIS 与 Mi TV 4S 协议生成方案。仅比较四个目标按键，按载波和脉冲精确去重。文件数、方案数与实际适配机型数不同。名称来自上游，可能包含内部编号。缺少独立品牌目录不排除同一厂商的其他方案可用。未做逐型号硬件实测。</p>
</main><script>
const rows=DATA;
const get=id=>document.getElementById(id);
function draw(){
 const c=get("cat").value, s=get("status").value, q=get("q").value.trim().toLowerCase(),body=get("results");body.replaceChildren();
 let count=0,groups=0;
 const list=[];
 for(const [cat,b,zh,v,m] of rows){
  if(c!==cat || ![b,zh,...m.map(a=>a[0])].join(" ").toLowerCase().includes(q))continue;
  const [o,u,t,volume,mute,power,all]=v;
  const kind=!o&&!u&&!v[10]&&!v[11]&&!v[14]?"未收录":!t?"无有效方案":!volume?"缺音量对":!all?"无完整组":all<t?"部分缺键":"每组四键齐全";
  if(s!=="全部状态"&&s!==kind)continue;
  list.push([zh,b,v,m,kind]);
 }
 list.sort((a,b)=>Number(!a[0])-Number(!b[0])||b[2][2]-a[2][2]);
 for(const [zh,b,v,m,kind] of list){
  count++;groups+=v[2];const tr=body.insertRow(),td=tr.insertCell(),label=zh&&zh!==b?zh+" · "+b:b;
  if(m.length){const d=document.createElement("details"),summary=document.createElement("summary");summary.textContent=label;d.append(summary);
    for(const [title,keys] of m){const div=document.createElement("div");div.textContent=keys+"　"+title;d.append(div)}td.append(d)}
  else td.textContent=label;
  for(const n of [v[0],v[1],v[10],v[11],v[14],v[13],v[15],...v.slice(2,7)])tr.insertCell().textContent=n;
  const badge=document.createElement("span");badge.textContent=kind;if(kind==="每组四键齐全")badge.className="ok";tr.insertCell().append(badge)
 }
 get("n").textContent="当前筛选　"+count+" 个品牌　·　"+groups+" 组方案"
}
for(const id of ["cat","status","q"])get(id).oninput=draw;
draw()</script></html>'''
(root/'build/IR-coverage.html').write_text(out.replace('DATA',json.dumps(rows,ensure_ascii=False).replace('<',r'\u003c')))
