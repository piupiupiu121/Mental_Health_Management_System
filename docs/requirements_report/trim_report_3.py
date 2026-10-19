# -*- coding: utf-8 -*-
from pathlib import Path
import re
p = Path(__file__).with_name("report.html")
html = p.read_text(encoding="utf-8")

def replace_para(prefix, replacement):
    global html
    pattern = r'<p(?: class="[^"]*")?>' + re.escape(prefix) + r'.*?</p>'
    html, n = re.subn(pattern, replacement, html, count=1, flags=re.S)
    if n != 1:
        raise RuntimeError(prefix)

replace_para("系统不提供医学诊断", '<p>系统不提供医学诊断、处方和紧急救援。AI输出只作为情绪支持与风险提示；中重度风险应提示用户联系专业医院、危机热线或紧急联系人。</p>')
replace_para("所选技术栈均为开源组件", '<p>技术栈均可使用开源组件，开发阶段在个人电脑配置MySQL、Redis和本地Chroma即可，部署使用普通服务器。成本主要是AI接口调用和服务器维护，按毕业设计规模可控。</p>')
replace_para("项目采用Spring Boot 3.2.5", '<p>项目采用Spring Boot 3.2.5和Java 17开发后端，使用Spring Security、JWT、MyBatis-Plus、MySQL和Redis处理认证、授权和数据访问<sup>[16][17]</sup>。前端使用Vue 3、TypeScript、Element Plus、Pinia和ECharts；在线沟通使用WebSocket/STOMP，AI回复使用流式接口。</p>')
p.write_text(html, encoding='utf-8')
body = html.split('<h1>七、参考文献</h1>')[0]
plain = re.sub(r'<[^>]+>', ' ', body)
plain = re.sub(r'\s+', ' ', plain)
chinese = len(re.findall(r'[\u4e00-\u9fff]', plain))
words = len(re.findall(r'[\u4e00-\u9fff]|[A-Za-z0-9]+', plain))
print(f"body Chinese chars: {chinese}")
print(f"body Chinese+Latin words: {words}")
