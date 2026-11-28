"""为页面截图生成本地索引、缩略图、总览和ZIP。依赖Pillow，仅用于交付图片。"""
import argparse
import html
import json
import math
import os
import pathlib
import urllib.parse
import zipfile
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parents[2]
DEFAULT = ROOT / '汇报材料/界面截图/新版界面-20261128'


def build(folder):
    manifest = json.loads((folder / '截图清单.json').read_text(encoding='utf-8-sig'))
    pages = manifest['pages']
    assert not manifest['errors'], manifest['errors']
    font_path = pathlib.Path('C:/Windows/Fonts/msyh.ttc')
    font = ImageFont.truetype(str(font_path), 18)
    heading = ImageFont.truetype(str(font_path), 32)
    small = ImageFont.truetype(str(font_path), 14)
    thumbnails = folder / '缩略图'
    thumbnails.mkdir(exist_ok=True)
    for i, page in enumerate(pages, 1):
        with Image.open(folder / page['file']) as source:
            # 缩略图只用于索引，原始整页截图保留。
            area = source.crop((0, 0, source.width, min(source.height, 960)))
            area.thumbnail((640, 720), Image.Resampling.LANCZOS)
            thumb = f'缩略图/{i:02d}.jpg'
            area.convert('RGB').save(folder / thumb, quality=88)
        page['thumbnail'] = thumb
    groups = [
        ('前台页面总览.png', '前台页面', [p for p in pages if p['mode'] == '桌面' and p['group'] == 'front'], 3, 420, 280),
        ('后台页面总览.png', '管理后台', [p for p in pages if p['mode'] == '桌面' and p['group'] == 'admin'], 3, 420, 280),
        ('手机页面总览.png', '手机页面', [p for p in pages if p['mode'] == '手机'], 6, 184, 454),
    ]
    for filename, title, selected, columns, width, height in groups:
        gap, label_height = 20, 40
        sheet = Image.new('RGB', (columns * (width + gap) + gap, 100 + math.ceil(len(selected) / columns) * (height + gap + label_height)), '#f1f4f8')
        draw = ImageDraw.Draw(sheet)
        draw.text((gap, 24), f'{title} · {len(selected)}页', font=heading, fill='#20344f')
        for i, page in enumerate(selected):
            x, y = gap + (i % columns) * (width + gap), 90 + (i // columns) * (height + label_height + gap)
            with Image.open(folder / page['file']) as source:
                top = source.crop((0, 0, source.width, min(source.height, 960)))
                top.thumbnail((width, height), Image.Resampling.LANCZOS)
                draw.rounded_rectangle((x, y, x + width, y + height), radius=5, fill='white', outline='#dbe1e9')
                sheet.paste(top, (x + (width - top.width) // 2, y))
            draw.text((x, y + height + 8), f'{i + 1:02d}  {page["title"]}', font=font if columns == 3 else small, fill='#263b56')
        sheet.save(folder / filename)
    labels = {'front': '前台', 'admin': '后台', 'public': '登录注册'}
    cards = []
    for i, page in enumerate(pages):
        esc = html.escape
        full = urllib.parse.quote(page['file'], safe='/')
        thumb = urllib.parse.quote(page['thumbnail'], safe='/')
        cards.append(f'''<button class="card" data-id="{i}" data-title="{esc(page['title'])}" data-group="{page['group']}" data-mode="{page['mode']}" data-file="{full}"><div class="preview {'mobile' if page['mode']=='手机' else ''}"><img loading="lazy" src="{thumb}" alt="{esc(page['title'])}"></div><div class="caption"><strong>{esc(page['title'])}</strong><span>{labels[page['group']]} · {page['mode']}</span></div></button>''')
    document = '''<!doctype html><html lang="zh-CN"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>智能二手交易系统 · 页面截图</title><style>
*{box-sizing:border-box}body{margin:0;background:#f3f5f8;color:#26364a;font:14px 'Microsoft YaHei',sans-serif}header{padding:32px max(24px,5vw);background:white;border-bottom:1px solid #e1e6ee}h1{font-size:26px;margin:0 0 10px}header p{color:#7c8797;line-height:1.8;margin:0}.controls{display:flex;gap:12px;flex-wrap:wrap;padding:24px max(24px,5vw);position:sticky;top:0;background:#f3f5f8ed;backdrop-filter:blur(8px);z-index:2}select,input,.toolbar button,.toolbar a{padding:10px 14px;border:1px solid #dce2eb;background:white;border-radius:5px;color:#405572;font:inherit}input{min-width:220px}#counter{align-self:center;color:#7d8a9b}.grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:24px;padding:0 max(24px,5vw) 40px}.card{background:white;border:1px solid #dce3ec;border-radius:8px;overflow:hidden;padding:0;text-align:left;cursor:pointer;color:inherit;min-width:0}.card:hover{border-color:#7295c6;box-shadow:0 4px 18px #193b6a12}.preview{height:240px;background:#e9edf3;overflow:hidden;display:flex;justify-content:center}.preview img{width:100%;height:100%;object-fit:cover;object-position:top}.preview.mobile img{width:auto;object-fit:contain}.caption{padding:18px;display:flex;justify-content:space-between;gap:12px}.caption strong{font-size:15px;font-weight:600}.caption span{font-size:12px;color:#8792a2;white-space:nowrap}dialog{width:94vw;height:94vh;max-width:1700px;padding:0;border:0;border-radius:8px}dialog::backdrop{background:#102139b8}.toolbar{position:sticky;top:0;padding:12px 18px;background:white;border-bottom:1px solid #dce3ed;display:flex;gap:10px;align-items:center}.toolbar strong{margin-right:auto}.toolbar a{text-decoration:none}.image-scroll{height:calc(94vh - 64px);overflow:auto;background:#edf0f5;text-align:center;padding:20px}.image-scroll img{max-width:100%;height:auto;background:white;box-shadow:0 2px 12px #18375915}#empty{padding:30px;text-align:center;color:#7d899b;display:none}@media(min-width:1600px){.grid{grid-template-columns:repeat(4,minmax(0,1fr))}}@media(max-width:900px){.grid{grid-template-columns:repeat(2,minmax(0,1fr))}}@media(max-width:600px){.grid{grid-template-columns:1fr}.caption{padding:14px}.controls{padding:16px}.toolbar{flex-wrap:wrap}.toolbar strong{width:100%}.preview{height:240px}}
</style></head><body><header><h1>智能二手交易系统 · 页面截图</h1><p>2026年11月28日 · COUNT张整页截图，包含桌面与手机布局。点击缩略图查看原图，可按页面名称搜索。<br>我的商品使用卖家账号，其余主要前台使用买家账号；选购页展示已确认需求及其候选结果。图片来自当前本机业务记录。</p></header><div class="controls"><select id="group"><option value="">全部页面</option><option value="front">前台</option><option value="admin">后台</option><option value="public">登录注册</option></select><select id="mode"><option value="桌面">桌面</option><option value="手机">手机</option><option value="">全部尺寸</option></select><input id="search" placeholder="搜索页面名称"><span id="counter"></span></div><main class="grid">CARDS</main><p id="empty">没有匹配的页面</p><dialog id="viewer"><div class="toolbar"><strong id="title"></strong><button id="prev">上一页</button><button id="next">下一页</button><a id="download" download>保存原图</a><button id="close">关闭</button></div><div class="image-scroll"><img id="full" alt="页面截图"></div></dialog><script>
const cards=[...document.querySelectorAll('.card')],group=document.querySelector('#group'),mode=document.querySelector('#mode'),search=document.querySelector('#search'),viewer=document.querySelector('#viewer');let active=null;function visible(){return cards.filter(c=>!c.hidden)}function filter(){for(const c of cards)c.hidden=!!((group.value&&c.dataset.group!==group.value)||(mode.value&&c.dataset.mode!==mode.value)||!c.dataset.title.toLowerCase().includes(search.value.trim().toLowerCase()));document.querySelector('#counter').textContent=visible().length+' 个页面';document.querySelector('#empty').style.display=visible().length?'none':'block'}function open(c){active=c;document.querySelector('#full').src=c.dataset.file;document.querySelector('#title').textContent=c.dataset.title+' · '+c.dataset.mode;const link=document.querySelector('#download');link.href=c.dataset.file;link.download=c.dataset.title+'.png';document.querySelector('.image-scroll').scrollTop=0;if(!viewer.open)viewer.showModal()}cards.forEach(c=>c.onclick=()=>open(c));[group,mode].forEach(c=>c.onchange=filter);search.oninput=filter;document.querySelector('#close').onclick=()=>viewer.close();function move(delta){const list=visible();open(list[(list.indexOf(active)+delta+list.length)%list.length])}document.querySelector('#prev').onclick=()=>move(-1);document.querySelector('#next').onclick=()=>move(1);document.onkeydown=e=>{if(viewer.open&&e.key==='ArrowRight')move(1);if(viewer.open&&e.key==='ArrowLeft')move(-1)};filter();
</script></body></html>'''.replace('COUNT', str(len(pages))).replace('CARDS', ''.join(cards))
    (folder / '页面截图索引.html').write_text(document, encoding='utf-8')
    archive = folder.parent / os.environ.get('SCREENSHOT_ARCHIVE', '智能二手交易系统-页面截图.zip')
    with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED, compresslevel=6) as bundle:
        for file in sorted(folder.rglob('*')):
            if file.is_file():
                bundle.write(file, pathlib.Path('页面截图') / file.relative_to(folder))
    print(json.dumps({'screenshots': len(pages), 'archive': str(archive), 'size_mb': round(archive.stat().st_size / 1024**2, 1)}, ensure_ascii=False))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('folder', nargs='?', default=str(DEFAULT))
    build(pathlib.Path(parser.parse_args().folder))
