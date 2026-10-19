# -*- coding: utf-8 -*-
from pathlib import Path
import re
p = Path(__file__).with_name("report.html")
html = p.read_text(encoding="utf-8")

def replace_block(pattern, replacement):
    global html
    html, n = re.subn(pattern, replacement, html, count=1, flags=re.S)
    if n != 1:
        raise RuntimeError(pattern[:40])

def replace_para(prefix, replacement):
    replace_block(r'<p(?: class="[^"]*")?>' + re.escape(prefix) + r'.*?</p>', replacement)

replace_para("系统按实际使用者划分为", '<p>系统按实际使用者划分为来访者、心理疏导师和数据管理员三类角色，共用登录入口，登录后进入不同工作界面。角色权限按责任划分，而不是只按页面切分。</p>')
replace_para("系统整体功能分为", '<p>系统整体功能分为账号与权限、心理测评、情绪记录与趋势、AI对话与危机预警、人工跟进与在线沟通、后台配置与运营管理六个模块。账号权限是基础，预警与人工跟进形成风险闭环。</p>')
replace_para("最终系统应具有", '')
replace_para("实施前应准备量表题库", '')
replace_para("本项目的核心不是让AI", '<p>本项目的核心不是让AI替心理疏导师做判断，而是把AI放在第一层倾听与信息整理的位置，把心理疏导师放在风险确认和人工干预的位置。系统记录测评、情绪打卡和对话，风险监测只负责发现线索并生成预警，最终处理仍由心理疏导师完成。这一方案考虑了大语言模型的交互能力<sup>[4][5]</sup>，也考虑隐私、安全和责任边界<sup>[6]</sup>。</p>')
replace_para("AI回复通过DeepSeek接口生成", '<p>AI回复通过DeepSeek接口生成，生成前使用Chroma检索心理知识，把相关片段加入提示词，降低模型随意回答的比例<sup>[9][10][11][12]</sup>。系统采用流式输出，模型异常时显示重试提示。出现预警不会阻止安抚回复，但页面必须提示来访者寻求人工帮助。</p>')

replace_block(r'<div class="table-title">表2-1 主要业务规则</div>.*?</table>', '''<div class="table-title">表2-1 主要业务规则</div>
<table>
<tr><th>规则类别</th><th>具体要求</th></tr>
<tr><td>角色与隐私</td><td>系统用RBAC控制角色功能，登录后签发JWT；密码用BCrypt保存，敏感字段与对话内容加密，匿名模式下只显示编号。</td></tr>
<tr><td>预警与处理</td><td>风险等级结合关键词、否定语境和会话上下文判断；同一会话结案前只保留一条有效预警，按最高风险更新，接警后才能查看脱敏会话。</td></tr>
<tr><td>数据权利</td><td>来访者可查看、导出和停用个人数据，无关角色不能看到真实身份与联系方式。</td></tr>
<tr><td>审计追溯</td><td>预警处理、配置修改、题库和知识库维护都记录操作者、模块、对象、时间与结果。</td></tr>
</table>''')
replace_block(r'<div class="table-title">表2-2 非功能需求</div>.*?</table>', '''<div class="table-title">表2-2 非功能需求</div>
<table>
<tr><th>维度</th><th>指标或要求</th></tr>
<tr><td>性能与并发</td><td>普通页面响应不超过500毫秒；AI完整响应不超过3秒，流式首字不超过1秒；测试环境支持至少50人同时在线对话。</td></tr>
<tr><td>安全与隐私</td><td>接口校验JWT，敏感字段加密，密码不可逆保存，关键操作留日志；首次使用提示隐私协议和知情同意。</td></tr>
<tr><td>可用性</td><td>支持PC和移动端主流浏览器；AI超时、网络中断和空消息给出明确提示，不暴露内部堆栈。</td></tr>
<tr><td>数据权利</td><td>用户有数据导出和账号停用入口；知识库与案例数据按权限访问。</td></tr>
</table>''')

p.write_text(html, encoding='utf-8')
body = html.split('<h1>七、参考文献</h1>')[0]
plain = re.sub(r'<[^>]+>', ' ', body)
plain = re.sub(r'\s+', ' ', plain)
chinese = len(re.findall(r'[\u4e00-\u9fff]', plain))
words = len(re.findall(r'[\u4e00-\u9fff]|[A-Za-z0-9]+', plain))
print(f"body Chinese chars: {chinese}")
print(f"body Chinese+Latin words: {words}")
