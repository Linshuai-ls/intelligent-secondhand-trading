"""从已下载的ESCI/SQID候选中扩充多卖家目录。--prepare只准备资料；--apply先备份再导入。"""
import argparse, collections, concurrent.futures, datetime, hashlib, html, io, json, pathlib, re, secrets, shutil, time, urllib.parse, urllib.request
import pymysql
from PIL import Image, ImageDraw, ImageFont

REPO = pathlib.Path(__file__).resolve().parents[1]
CHAT = REPO.parent
SOURCE = CHAT / '测试数据/ESCI-SQID'
OUT = CHAT / '测试数据/多卖家演示商品'
# 按原始标题人工复核：排除背包误归电脑、海绵误归电器、贴纸误归游戏等。
# 每项为候选下标、中文展示名、人民币演示价格；备选用于图片失效或同图去重。
PLANS = {
 '电脑与配件': [(3,'LG UltraGear 34英寸曲面显示器',1000),(5,'ASUS ROG XG279Q 27英寸显示器',800),(8,'Lenovo Flex 5 13英寸笔记本',900),(9,'HP Elite 台式电脑与显示器套装',1100),(10,'Dell Latitude 3510 15.6英寸笔记本',1900),(12,'MSI Optix 27英寸曲面显示器',850),(15,'HP Omen 17英寸游戏笔记本',2600),(16,'ASUS VivoBook 15.6英寸笔记本',1800),(17,'HP VH240a 23.8英寸显示器',350),(18,'Apple MacBook Pro 13英寸笔记本',1800),(21,'Logitech C920 高清摄像头',180),(23,'MSI GS66 Stealth 15.6英寸游戏笔记本',3500),(25,'Deco Gear 43英寸超宽显示器',1500),(27,'Samsung C27HG70 27英寸曲面显示器',900),(28,'Razer Blade Pro 17英寸游戏笔记本',4200),(14,'LUXCOMS RGB 大号桌面鼠标垫',40)],
 '手机与平板': [(8,'Samsung Galaxy S7 32GB手机',280),(9,'Apple iPad Air 2 64GB平板',600),(10,'Lenovo Tab M10 Plus 10.3英寸平板',650),(11,'Apple iPhone 11 Pro 512GB手机',1800),(12,'Dragon Touch K10 10英寸平板',400),(13,'Samsung Galaxy S8 Plus 64GB手机',450),(14,'Samsung Galaxy Tab A 10.1英寸平板',650),(15,'Samsung Galaxy S10 Plus 512GB手机',900),(16,'ZTE Blade T2 Lite 16GB手机',150),(17,'Samsung Galaxy Note 8 64GB手机',500),(18,'LG V40 ThinQ 64GB手机',450),(19,'Apple iPad 10.2英寸32GB平板',900),(21,'Samsung Galaxy S6 32GB手机',250),(22,'Apple iPad Pro 11英寸128GB平板',2000),(23,'Xiaomi Redmi Note 8 64GB手机',600),(24,'Apple iPhone 11 64GB绿色手机',1200),(26,'Apple iPhone XS Max 64GB手机',1100),(29,'Nokia 1.4 32GB手机',220)],
 '图书与学习用品': [(5,'Junie B. Jones 英文儿童故事套装',45),(6,'Men Without Women 英文小说',35),(7,'Beautiful Oops 艺术启蒙绘本',28),(10,'Our Best Friends 英文读物',20),(11,'龙骑士系列英文文学评论',35),(12,'非洲整体健康英文参考读物',30),(13,'多元文化家庭治疗英文参考书',60),(14,'Human Croquet 英文小说',25),(15,'All the Light We Cannot See 英文小说',40),(16,'手杖木雕工艺英文指南',35),(17,'Woodcraft 木工技法英文图书',55),(18,'空白漫画分格绘画本',15),(19,'Positive Parenting for Autism 英文育儿读物',30),(21,'100 Perfect Hair Days 发型教程',25),(23,'River Rose 儿童英文绘本',20),(24,'Home Organization 家庭收纳英文指南',20),(25,'The Fallout Saga 游戏文化英文读物',35),(27,'The Rare Coin Score 英文小说',25),(29,'Beethoven 钢琴奏鸣曲第一卷乐谱',60)],
 '数码影音': [(6,'KODAK Smile 即拍数码相机',600),(8,'Ultimate Ears MEGABOOM 3 蓝牙音箱',400),(9,'Sennheiser Momentum 真无线耳机',600),(11,'Bose QuietComfort 35 II 银色降噪耳机',700),(12,'Fostex TH-900mk2 头戴式耳机',1800),(13,'Sennheiser RS120 II 无线耳机',350),(14,'Elgato Cam Link 4K 视频采集器',550),(16,'Moto Insta-Share 便携投影仪',350),(17,'Beats Solo3 玫瑰金无线耳机',450),(18,'Bose QuietComfort 35 II 玫瑰金耳机',750),(19,'Canon PowerShot ELPH 190 IS 数码相机',550),(22,'Panasonic LUMIX ZS70K 数码相机',1000),(23,'Powerbeats 无线运动耳机',350),(24,'Sony WH-1000XM3 银色降噪耳机',700),(26,'Samsung AKG N700NC 降噪耳机',600),(27,'Chilison 入耳式降噪耳机',90),(28,'iHome IBT33 蓝牙音箱',100),(29,'Beats Pro 黑色头戴式耳机',800)],
 '家用电器': [(6,'Cuisinart DCC-3200 咖啡机',250),(7,'SEVEN&ME 意式咖啡机与奶泡机',450),(8,'Dyson V7 Animal 无线吸尘器',600),(9,'Dyson HP01 冷暖空气净化器',900),(10,'Keurig K150 商用胶囊咖啡机',500),(11,'Espressione 不锈钢意式咖啡机',600),(14,'Dyson V7 吸尘器与清洁配件套装',650),(15,'USB 充电便携榨汁杯',60),(16,'Holmes 桌面空气净化器',120),(17,'Bissell Cleanview 2486 吸尘器',260),(18,'Zeppoli 1.7L玻璃电热水壶',70),(19,'Hoover WindTunnel Max 吸尘器',300),(21,'Hoover WindTunnel 3 吸尘器',350),(22,'Diguo 平衡式虹吸咖啡壶',200),(23,'Eureka PowerSpeed 直立吸尘器',230),(24,'Mueller 800W手持料理棒',100),(26,'Panasonic NN-SN686S 微波炉',380)],
 '家具': [(0,'人体工学高背网布办公椅',400),(2,'VIVOHOME 白色圆形边几两件套',220),(3,'Dolonm 丝绒旋转办公椅',160),(5,'FSOBEIIALEO 可折叠收纳凳',45),(6,'BestOffice 高背电竞办公椅',220),(8,'Ashley Bolanburg 升降茶几',500),(9,'Best Choice 木纹餐桌椅五件套',800),(10,'网布靠背升降办公椅',120),(11,'Kings Brand 双门玻璃书柜',250),(12,'Mr IRONSTONE 47英寸长条桌',200),(13,'Lexi 胡桃木色餐桌',400),(14,'Acanva 人造皮三人沙发',900),(15,'Allewie 户外藤编桌椅七件套',650),(16,'Chairus 粉色升降梳妆椅',150),(17,'Arden 木质沙发床与床垫',600),(19,'Tribesigns 四层双抽屉书架',180),(20,'Furniwell 单人按摩躺椅',400),(23,'Caffoz 双抽屉学习书桌',200),(24,'Teraves L形转角书桌',260),(25,'无扶手升降办公椅',140),(26,'Nolany L形组合沙发',1000),(27,'COSMOLiving 玻璃餐桌',450),(29,'Merax 木质餐桌椅六件套',750)],
 '运动与户外': [(0,'Nike Dri-FIT 男士篮球短裤',50),(2,'Alvantor 六角户外遮阳帐篷',350),(3,'Figure Out 球队训练背心套装',60),(4,'TETON Celsius 户外睡袋',150),(5,'BRONAX 高帮运动鞋',60),(6,'XMark 六角哑铃与三层置物架套装',1200),(7,'YAKIMA SkyRise 车顶帐篷围挡',200),(8,'Mobihome 六人露营帐篷',300),(11,'Thorn Buster 自行车防刺内衬',15),(12,'AW 26英寸电助力自行车后轮改装套件',300),(13,'TETON LEEF 木乃伊式睡袋',180),(16,'10×30英尺户外活动帐篷',400),(17,'ROCKBROS 自行车上管手机包',35),(18,'Tiny Land 儿童游戏帐篷',80),(20,'Nike Team Hustle 儿童篮球鞋',60),(21,'Juin Tech F1 自行车碟刹套装',180),(22,'Coleman 八人速搭露营帐篷',450),(23,'BUCKLOS 山地车轮组',260),(24,'Nike Kyrie Flytrap II 篮球鞋',100),(25,'ODI Ruffian 自行车把套',20),(27,'GDY 户外折叠遮阳帐篷',380),(28,'Venzo 公路骑行鞋',100),(29,'NOOYME 男士骑行短裤',40)],
 '服饰与鞋包': [(0,'拼图主题印花T恤',20),(2,'Disney 米妮印花T恤',25),(3,'REEBOW TACTICAL 多功能双肩背包',80),(4,'婴幼儿灯芯绒背带裙',25),(5,'Tommy Hilfiger 男童格纹衬衫',40),(6,'女士透明粗跟凉鞋',60),(7,'英文趣味印花T恤',20),(8,'Wrangler 女款牛仔夹克',80),(9,'元素周期表主题印花T恤',25),(10,'Cole Haan 女款保暖外套',150),(12,'爪印图案棉质T恤',20),(14,'女士V领图案T恤',25),(15,'Van Heusen 男士条纹衬衫',40),(16,'Van Heusen 男士白色牛津衬衫',35),(17,'Wonder Woman 披风造型T恤',30),(18,'节日图案印花T恤',20),(19,'Veranee 女士碎花上衣',35),(20,'ioiom 女士高领长袖连衣裙',60),(21,'DeMarini Voodoo 棒球双肩背包',60),(22,'情人节主题印花T恤',20),(23,'婴幼儿摇粒绒连体外套',45),(24,'Chicago 棒球主题T恤',25),(25,'小笼包图案印花T恤',25),(26,'Grey’s Anatomy 白色实验服',35),(27,'Gildan 女士棉质T恤两件套',35),(28,'National Parks 徒步主题T恤',25),(29,'MUXXN 女士系带连衣裙',70)],
 '兴趣与娱乐': [(6,'MasterPieces 糖果店750片拼图',25),(7,'PlayMonster Stratego 策略桌游',45),(8,'Marshall JVM205H 吉他音箱头',1800),(9,'Sony PlayStation 4 Pro 1TB游戏主机',1200),(10,'Carson Dellosa 西班牙语宾果桌游',25),(11,'Wit’s End 益智桌游',50),(13,'TrackMania Turbo PS4游戏',40),(14,'Xbox 红色无线游戏手柄',160),(15,'Assassin’s Creed Unity Xbox游戏',35),(16,'Catan 卡坦岛基础版桌游',120),(17,'Xbox Midnight Forces 无线游戏手柄',180),(18,'Gang Beasts Xbox游戏',50),(19,'MLB The Show 21 PS4游戏',50),(21,'Jasmine S34C 木吉他',350),(23,'Fender Player 电吉他',2600),(24,'Codenames Disney 家庭桌游',60),(25,'Ace Combat 7 PS4游戏',50),(26,'PlayStation DualSense 无线游戏手柄',260),(27,'Madden NFL 21 PS4游戏',40),(28,'LEGO Worlds Xbox游戏',40),(29,'NUX Sculpture 吉他压缩效果器',150)],
 '家居日用': [(6,'Simple Modern 儿童保温水瓶',45),(7,'Pinnacle 保温防漏午餐盒',35),(8,'Wildkin 儿童保温午餐袋',25),(9,'Calphalon 5夸脱不锈钢汤锅',100),(10,'All-Clad C4 铜芯带盖奶锅',180),(11,'Venture Pal 半加仑运动水壶',25),(12,'Zak Designs 32盎司运动水瓶',20),(13,'OXO 厨房工具三件套',35),(14,'Takeya 32盎司保温水瓶',60),(15,'Kosdeg 锤纹铜水壶',50),(16,'DEARRAY 硼硅玻璃运动水瓶',25),(18,'COOL GEAR 64盎司运动水壶',30),(19,'15盎司陶瓷咖啡杯',20),(20,'BOTTLE BOTTLE 半加仑吸管水壶',30),(21,'Contigo 20盎司玻璃水杯',35),(22,'Komax 三格饭盒五件套',50),(23,'可丽饼摊饼工具四件套',20),(24,'OXO 硅胶烘焙铲',15),(25,'Spoontiques 保温旅行杯',25),(26,'带隐藏收纳底座的不锈钢水瓶',25),(27,'带盖木质收纳盒',35),(28,'Thermoflask 双层保温水瓶',45),(29,'ZEN’S BAMBOO 抽屉式桌面收纳盒',25)]
}
NAMES = ['青禾闲置','北辰数码','林间书屋','拾光生活','星河好物','云杉小铺','知行装备','木棉集物','晴川闲置','南风物集']


def prepare():
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT/'images').mkdir(exist_ok=True)
    candidates=json.loads((SOURCE/'processed/分类候选.json').read_text(encoding='utf-8'))
    originals=json.loads((CHAT/'测试数据/智能二手交易测试集-v2/sources.json').read_text(encoding='utf-8'))
    old_ids={x['source_id'] for x in originals}; hashes={x['image_sha256'] for x in originals}
    chosen=[]; rejected=[]
    def fetch(item):
        cat,index,name,price=item;r=candidates[cat][index];pid=r['product_id'];url=r['image_url']
        try:
            assert urllib.parse.urlsplit(url).scheme=='https' and urllib.parse.urlsplit(url).hostname=='m.media-amazon.com'
            cached=SOURCE/'processed/images'/(pid+'.jpg')
            if cached.exists():raw=cached.read_bytes()
            else:
                req=urllib.request.Request(url,headers={'User-Agent':'SecondhandCourseDataset/1.0'})
                with urllib.request.urlopen(req,timeout=12) as response:raw=response.read(5*1024*1024+1)
            assert 200<len(raw)<=5*1024*1024
            with Image.open(io.BytesIO(raw)) as image:
                image.load(); assert min(image.size)>=150
                ext={'JPEG':'jpg','PNG':'png','WEBP':'webp'}[image.format]
                width,height=image.size
            image_path=OUT/'images'/(pid+'.'+ext);image_path.write_bytes(raw)
            return {'source_id':pid,'name':name,'category':cat,'price':price,'brand':r.get('product_brand') or '', 'original_title':r['product_title'],'image_url':url,'image_file':str(image_path.relative_to(OUT)).replace('\\','/'),'sha256':hashlib.sha256(raw).hexdigest(),'width':width,'height':height}
        except Exception as exc:return {'source_id':pid,'category':cat,'error':type(exc).__name__}
    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
        for cat,plans in PLANS.items():
            work=[(cat,i,n,p) for i,n,p in plans if candidates[cat][i]['product_id'] not in old_ids]
            for result in pool.map(fetch,work):
                if 'error' in result:rejected.append(result);continue
                if result['sha256'] in hashes:continue
                if sum(p['category']==cat for p in chosen)>=10:continue
                hashes.add(result['sha256']);chosen.append(result)
            print(cat,sum(p['category']==cat for p in chosen),flush=True)
    report={'dataset':'Amazon ESCI + SQID','sources':['https://github.com/amazon-science/esci-data','https://huggingface.co/datasets/crossingminds/shopping-queries-image-dataset'],'products':chosen,'download_failures':rejected,'description':'原始标题与目录图片为底稿；中文展示名、人民币价格和二手属性为演示设定。图片不作为实物成色证明。'}
    (OUT/'准备结果.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    assert len(chosen)==100 and len(hashes)==150,'每类必须准备10件新商品且不与旧50张主图重复'
    font_path=pathlib.Path('C:/Windows/Fonts/msyh.ttc')
    font=ImageFont.truetype(str(font_path),15) if font_path.exists() else ImageFont.load_default()
    sheet=Image.new('RGB',(1200,1500),'white');draw=ImageDraw.Draw(sheet)
    for i,p in enumerate(chosen):
        image=Image.open(OUT/p['image_file']).convert('RGB');image.thumbnail((108,105));x=(i%10)*120;y=(i//10)*150
        sheet.paste(image,(x+(120-image.width)//2,y));draw.text((x+3,y+108),str(i+1)+' '+p['name'][:7],font=font,fill='black')
    sheet.save(OUT/'图片核对.jpg',quality=90)
    print(json.dumps({'prepared':len(chosen),'unique_images_with_existing':len(hashes),'output':str(OUT)},ensure_ascii=False))


def attributes(product, i):
    cat=product['category'];facts={'condition':['九成新','八成新','九成新','全新'][i%4],'usageMonths':str([3,6,12,1,18][i%5]),'brand':product['brand'] or product['name'].split()[0]}
    if facts['condition']=='全新':facts['usageMonths']='0'
    if i%3: facts['accessories']={'电脑与配件':'电源线','手机与平板':'充电线','图书与学习用品':'防护书套','数码影音':'收纳袋','家用电器':'使用说明书','家具':'安装工具','运动与户外':'收纳袋','服饰与鞋包':'防尘袋','兴趣与娱乐':'外包装盒','家居日用':'外包装盒'}[cat]
    if cat in ['电脑与配件','手机与平板','数码影音','家用电器']:facts['repairHistory']='维修过' if i%5==3 and facts['condition']!='全新' else '未维修'
    if cat=='电脑与配件':
        if any(k in product['name'] for k in ['笔记本','台式','显示器']):facts.update(screenCondition='轻微划痕' if i%4==1 else '无划痕',powerAdapter='附带')
        if any(k in product['name'] for k in ['笔记本','台式']):
            memory=re.search(r'(\d+)\s*GB\s*(?:DDR\d?|RAM|Memory)',product['original_title'],re.I)
            storage=re.search(r'(\d+)\s*(GB|TB)\s*(?:PCI[ -]?E|SSD|HDD|eMMC|Storage)',product['original_title'],re.I)
            if i%4 and memory:facts['memoryGb']=memory.group(1)
            if storage:facts['storageGb']=str(int(storage.group(1))*(1024 if storage.group(2).upper()=='TB' else 1))
    elif cat=='手机与平板':
        storage=re.search(r'(\d+)GB',product['name'],re.I)
        if storage:facts['storageGb']=storage.group(1)
        facts.update(screenCondition='轻微划痕' if i%3==1 else '无划痕')
        if re.search(r'\blocked\b',product['original_title'],re.I):facts['networkLock']='有锁'
        elif re.search(r'\bunlocked\b',product['original_title'],re.I):facts['networkLock']='无锁'
        if i%3:facts['batteryHealth']=str([83,88,92,96][i%4])
    elif cat=='图书与学习用品':
        facts.update(annotations='少量划线' if i%3==1 else '无划线')
        if i%3:facts['missingPages']='无缺页'
    elif cat=='数码影音':facts.update(functionalCondition='正常',connection='无线' if any(k in product['name'] for k in ['无线','蓝牙']) else '有线')
    elif cat=='家用电器':
        facts.update(functionalCondition='正常',cleanliness='已清洁')
        voltage=re.search(r'\b(\d{3})\s*(?:V\b|volts?\b)',product['original_title'],re.I)
        if voltage:facts['voltage']=voltage.group(1)
    elif cat=='家具':facts.update(assembly='已组装',pickup='支持自提',surfaceCondition='轻微磕碰' if i%3==1 else '无明显磕碰')
    elif cat=='运动与户外':facts.update(functionalCondition='正常',maintenance='已保养',wear='轻微磨损')
    elif cat=='服饰与鞋包':
        facts.update(cleanliness='未清洗' if facts['condition']=='全新' else '已清洗',stains='无污渍')
        if facts['condition']!='全新':facts['wear']='轻微磨损'
    elif cat=='兴趣与娱乐':facts.update(functionalCondition='正常',packaging='无原包装' if i%3==1 else '原包装',partsComplete='齐全')
    elif cat=='家居日用':facts.update(cleanliness='已清洁',quantity='1',damage='无破损')
    return facts


def apply():
    cfg=json.loads((CHAT/'开发环境/本地配置/数据库账号.json').read_text(encoding='utf-8-sig'))
    assert cfg['database']=='secondhand' and cfg['port']==3307
    prepared=json.loads((OUT/'准备结果.json').read_text(encoding='utf-8'));products=prepared['products']
    assert len(products)==100 and collections.Counter(p['category'] for p in products)=={c:10 for c in PLANS}
    for p in products:assert hashlib.sha256((OUT/p['image_file']).read_bytes()).hexdigest()==p['sha256']
    request=urllib.request.Request('http://127.0.0.1:9090/login',data=json.dumps({'username':'buyer','password':cfg['buyer_password'],'role':'USER'}).encode(),headers={'Content-Type':'application/json'})
    with urllib.request.urlopen(request,timeout=10) as response:login=json.load(response)
    assert login['code']=='200'
    with urllib.request.urlopen(urllib.request.Request('http://127.0.0.1:9090/guide/config',headers={'token':login['data']['token']}),timeout=10) as response:schema=json.load(response)['data']
    for cat in PLANS:
        for i,p in enumerate(x for x in products if x['category']==cat):
            for field,value in attributes(p,i).items():
                assert field in schema['fields'],field
                if field in schema['options']:assert value in schema['options'][field],field
    con=pymysql.connect(host='127.0.0.1',port=cfg['port'],user=cfg['username'],password=cfg['app_password'],database=cfg['database'],charset='utf8mb4',autocommit=False,cursorclass=pymysql.cursors.DictCursor)
    backup=CHAT/'开发环境/本地配置/变更备份'/('多卖家扩充_'+datetime.datetime.now().strftime('%Y%m%d_%H%M%S'));backup.mkdir(parents=True)
    snapshot={}
    with con.cursor() as c:
        c.execute('SHOW TABLES');tables={next(iter(r.values())) for r in c.fetchall()}
        for t in ['goods','user','goods_profile','demo_catalog_item','demo_market_seller','demo_market_item']:
            if t in tables:c.execute('SELECT * FROM `'+t+'`');snapshot[t]=c.fetchall()
        c.execute('SELECT COUNT(*) AS n FROM orders');order_count=c.fetchone()['n']
    (backup/'修改前.json').write_text(json.dumps(snapshot,ensure_ascii=False,indent=2,default=str),encoding='utf-8')
    with con.cursor() as c:
        c.execute('CREATE TABLE IF NOT EXISTS demo_market_seller(username VARCHAR(80) PRIMARY KEY,user_id INT NOT NULL,nickname VARCHAR(80) NOT NULL) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4')
        c.execute('CREATE TABLE IF NOT EXISTS demo_market_item(source_id VARCHAR(40) PRIMARY KEY,goods_id INT NOT NULL,image_hash VARCHAR(64) NOT NULL) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4')
    credentials=CHAT/'开发环境/本地配置/多卖家演示账号.json';accounts=json.loads(credentials.read_text(encoding='utf-8')) if credentials.exists() else []
    previous_path=OUT/'导入结果.json'
    previous=json.loads(previous_path.read_text(encoding='utf-8')) if previous_path.exists() else {}
    if previous_path.exists():shutil.copy2(previous_path,backup/'上次导入记录.json')
    known={r['source_id']:r for r in previous.get('manifest',[])}
    by_name={a['username']:a for a in accounts};added=0;created_sellers=0;manifest=[]
    now=datetime.datetime.now().strftime('%Y-%m-%d %H:%M:%S');uploads=REPO/'springboot/files'
    try:
        with con.cursor() as c:
            for i,nickname in enumerate(NAMES,1):
                username='demo_member_%02d'%i;c.execute('SELECT * FROM demo_market_seller WHERE username=%s',(username,));existing=c.fetchone()
                if existing:assert username in by_name;continue
                c.execute('SELECT id FROM user WHERE username=%s',(username,));assert c.fetchone() is None,'不覆盖同名真实账号'
                account={'username':username,'password':secrets.token_urlsafe(24),'name':nickname,'role':'USER'}
                c.execute("INSERT INTO user(username,password,name,role) VALUES(%s,%s,%s,'USER')",(username,account['password'],nickname));account['id']=c.lastrowid
                c.execute('INSERT INTO demo_market_seller(username,user_id,nickname) VALUES(%s,%s,%s)',(username,account['id'],nickname));by_name[username]=account;created_sellers+=1
            accounts=list(by_name.values());credentials.write_text(json.dumps(accounts,ensure_ascii=False,indent=2),encoding='utf-8')
            for j in range(10):
                for ci,cat in enumerate(PLANS):
                    p=[x for x in products if x['category']==cat][j]
                    c.execute('SELECT goods_id FROM demo_market_item WHERE source_id=%s',(p['source_id'],));old=c.fetchone()
                    if old:manifest.append({**known.get(p['source_id'],{}),'goods_id':old['goods_id'],'source_id':p['source_id'],'category':cat,'existing':True});continue
                    seller=by_name['demo_member_%02d'%((ci+j%5*2)%10+1)]
                    facts=attributes(p,j);target=uploads/('demo-expanded-'+pathlib.Path(p['image_file']).name);shutil.copy2(OUT/p['image_file'],target)
                    image='http://localhost:9090/files/'+target.name
                    usage='未使用' if facts['condition']=='全新' else '已使用'+facts['usageMonths']+'个月'
                    content='<p>'+html.escape(p['name'])+'，'+facts['condition']+'，'+usage+'。</p>'
                    if 'accessories' in facts:content+='<p>附带：'+html.escape(facts['accessories'])+'。</p>'
                    content+='<p>主图为型号参考图，具体情况可联系卖家确认。</p>'
                    city=['广州','深圳','杭州','成都','南京'][j%5]
                    c.execute("INSERT INTO goods(name,price,content,address,img,date,status,category,user_id,sale_status,read_count,archived) VALUES(%s,%s,%s,%s,%s,%s,'通过',%s,%s,'上架',0,0)",(p['name'],p['price'],content,city,image,now[:10],cat,seller['id']));gid=c.lastrowid
                    declared={k:{'value':v,'sellerId':seller['id'],'updatedAt':now,'inquiryId':None} for k,v in facts.items()}
                    c.execute('INSERT INTO goods_profile(goods_id,version,facts,updated_at) VALUES(%s,1,%s,%s)',(gid,json.dumps(declared,ensure_ascii=False),now))
                    c.execute('INSERT INTO demo_market_item(source_id,goods_id,image_hash) VALUES(%s,%s,%s)',(p['source_id'],gid,p['sha256']));added+=1
                    manifest.append({'goods_id':gid,'source_id':p['source_id'],'name':p['name'],'category':cat,'price':p['price'],'seller_id':seller['id'],'seller_name':seller['name'],'image':image,'sha256':p['sha256'],'facts':facts})
            c.execute('SELECT COUNT(*) AS n FROM orders');assert c.fetchone()['n']==order_count
        con.commit()
    except Exception:con.rollback();raise
    finally:con.close()
    report={'added':added,'new_seller_accounts':created_sellers,'seller_accounts':len(accounts),'backup':str(backup),'manifest':manifest,'description':prepared['description']}
    (OUT/'导入结果.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'added':added,'seller_accounts':len(accounts),'backup_created':True},ensure_ascii=False))


if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('--prepare',action='store_true');parser.add_argument('--apply',action='store_true');args=parser.parse_args()
    if args.prepare:prepare()
    elif args.apply:apply()
    else:print(json.dumps({'target_new_products':100,'categories':10,'new_sellers':10,'writes':False}))
