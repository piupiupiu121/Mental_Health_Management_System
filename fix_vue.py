# -*- coding: utf-8 -*-
import re, os

def fix_vue(path):
    with open(path, 'r', encoding='utf-8') as f:
        content = f.read()
    
    # Count Chinese characters before
    before = len(re.findall(r'[\u4e00-\u9fff\uff00-\uffef\u3000-\u303f]', content))
    
    replacements = [
        # Longest patterns first (order matters)
        ('?????????????????????', '查看您的情感变化记录、心理评估与 AI 对话历史'),
        ('?????????????? AI ???<br/>?????????????????????',
         '开始使用情感打卡、心理评估或与 AI 对话<br/>您的活动记录将在这里自动呈现'),
        ('???????...', '暂无活动记录'),
        ('??????????...', '正在加载数据...'),
        ('??????', '暂无数据'),     # chart empty
        ('?????', '时间线'),         # section title
        ('? 7 ?', '近 7 天'),
        ('? 30 ?', '近 30 天'),
        ('? 3 ??', '近 3 个月'),
        ('AI ??', 'AI 对话'),
        ('????', '时间范围'),   # will be replaced by more specific patterns below
        ('????', '情感趋势'),   # chart title
        ('????', '情感标签'),   # chart title
    ]
    
    for old, new in replacements:
        content = content.replace(old, new)
    
    # Context-specific replacements (based on surrounding HTML)
    # Filter labels
    content = re.sub(r'<span class="filter-label">\?\?\?\?</span>', 
                    '<span class="filter-label">时间范围</span>', content, count=1)
    content = re.sub(r'<span class="filter-label">\?\?\?\?</span>', 
                    '<span class="filter-label">数据类型</span>', content, count=1)
    
    # Stat card labels
    content = content.replace('class="stat-label">????</span>', 'class="stat-label">情感打卡</span>', 1)
    content = content.replace('class="stat-label">????</span>', 'class="stat-label">心理评估</span>', 1)
    content = content.replace('class="stat-label">AI ??</span>', 'class="stat-label">AI 对话</span>', 1)
    content = content.replace('class="stat-label">???? /5</span>', 'class="stat-label">平均强度 /5</span>', 1)
    
    # Type tab labels
    content = content.replace('class="type-tab"', 'class="type-tab"', 1)  # this won't match
    
    # Page header
    content = re.sub(r'<h1 class="page-title">\?\?\?\?</h1>',
                    '<h1 class="page-title">历史趋势</h1>', content)
    content = re.sub(r'<p class="page-desc">\?\?\?\?\?\?\?\?\?\?\?\?\?\?\?\?\?\?\?\?\?\?</p>',
                    '<p class="page-desc">查看您的情感变化记录、心理评估与 AI 对话历史</p>', content)
    
    # Day options
    content = content.replace('label: "? 7 ?"', 'label: "近 7 天"')
    content = content.replace('label: "? 30 ?"', 'label: "近 30 天"')
    content = content.replace('label: "? 3 ??"', 'label: "近 3 个月"')
    
    # Type options
    content = content.replace('label: "??",', 'label: "全部",')
    
    # Chart titles
    content = re.sub(r'<h3 class="chart-title">\?\?\?\?</h3>', 
                    '<h3 class="chart-title">情感趋势</h3>', content, count=1)
    content = re.sub(r'<h3 class="chart-title">\?\?\?\?</h3>', 
                    '<h3 class="chart-title">情感标签</h3>', content, count=1)
    
    # Chart empty
    content = content.replace('class="chart-empty">??????</div>', 'class="chart-empty">暂无数据</div>', 1)
    content = content.replace('class="chart-empty">??????</div>', 'class="chart-empty">暂无数据</div>', 1)
    
    # Section title
    content = re.sub(r'<h3 class="section-title">\?\?\?\?\?\?</h3>', 
                    '<h3 class="section-title">时间线</h3>', content)
    
    # Empty timeline state
    content = content.replace('class="empty-title">???????</h3>', 'class="empty-title">暂无活动记录</h3>')
    
    # Detail buttons
    content = content.replace('>??????</el-button>', '>查看详细报告</el-button>', 1)
    content = content.replace('>????</el-button>', '>继续对话</el-button>', 1)
    
    # End text
    content = content.replace('>? ???</span>', '>共 {0} 条</span>')
    
    # Loading text
    content = content.replace('>??????????...</p>', '>正在加载数据...</p>')
    
    # Avg intensity stat
    content = content.replace('???? /5', '平均强度 /5')
    
    # Detail content labels
    content = content.replace('?? {{ item.detail?.intensity || 0 }}/5 ?',
                             '强度 {{ item.detail?.intensity || 0 }}/5 |')
    
    # Message count in detail
    content = content.replace('{{ item.detail?.messageCount || 0 }} ???',
                             '{{ item.detail?.messageCount || 0 }} 条消息')
    
    # Comments (script section)
    for old_qm in ['????', '????', '????', '????', '????']:
        if old_qm in content:
            # Only replace if it's a comment context
            content = content.replace('// ===== ' + old_qm + ' =====', '// ===== section =====')
    
    after = len(re.findall(r'[\u4e00-\u9fff\uff00-\uffef\u3000-\u303f]', content))
    print(f'{os.path.basename(path)}: Chinese chars {before} -> {after}')
    
    with open(path, 'w', encoding='utf-8') as f:
        f.write(content)

fix_vue('D:/Mental_Health_Management_System/mindbridge-web/src/views/user/TrendsView.vue')
print('Done')