import sys, codecs
sys.stdout = codecs.getwriter('utf-8')(sys.stdout.buffer, 'replace')

path = r'D:\Mental_Health_Management_System\mindbridge-server\src\main\java\com\mindbridge\service\impl\AssessmentServiceImpl.java'
with open(path, 'r', encoding='utf-8', errors='replace') as f:
    content = f.read()

# PHQ-9 block - replace everything from '"PHQ-9", new String[]{' to '};'
start = content.index('"PHQ-9", new String[]{')
end = content.index('};', start) + 2

new_phq9 = ('"PHQ-9", new String[]{\n'
    + '            \"当前无明显抑郁症状，继续保持良好的心态。\",\n'
    + '            \"存在轻度抑郁症状，建议关注自己的情绪变化，适当放松和运动。\",\n'
    + '            \"存在中度抑郁症状，建议寻求心理咨询或专业帮助。\",\n'
    + '            \"存在中重度抑郁症状，建议尽快寻求专业医生的帮助。\",\n'
    + '            \"存在重度抑郁症状，强烈建议立即寻求专业医疗帮助。\"\n'
    + '        }')

content = content[:start] + new_phq9 + content[end:]

# GAD-7 block
start = content.index('"GAD-7", new String[]{')
end = content.index('};', start) + 2

new_gad7 = ('"GAD-7", new String[]{\n'
    + '            \"当前无明显焦虑症状，请继续保持。\",\n'
    + '            \"存在轻度焦虑症状，建议进行放松训练和正念练习。\",\n'
    + '            \"存在中度焦虑症状，建议寻求专业的心理辅导。\",\n'
    + '            \"存在重度焦虑症状，强烈建议尽快寻求专业医生帮助。\"\n'
    + '        }')

content = content[:start] + new_gad7 + content[end:]

with open(path, 'w', encoding='utf-8') as f:
    f.write(content)

print('OK')
