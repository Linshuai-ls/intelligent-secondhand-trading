const http=require('http'),fs=require('fs'),path=require('path');
const root=path.resolve(__dirname,'../vue/dist');
const types={'.html':'text/html;charset=utf-8','.js':'application/javascript;charset=utf-8','.css':'text/css;charset=utf-8','.png':'image/png','.jpg':'image/jpeg','.svg':'image/svg+xml','.woff':'font/woff','.ttf':'font/ttf'};
http.createServer((req,res)=>{
  if(req.method!=='GET'&&req.method!=='HEAD'){res.writeHead(405);res.end();return;}
  let file;try{file=path.resolve(root,'.'+decodeURIComponent(new URL(req.url,'http://localhost').pathname));}catch(e){res.writeHead(400);res.end();return;}
  if(!file.startsWith(root+path.sep)&&file!==root){res.writeHead(403);res.end();return;}
  if(!fs.existsSync(file)||!fs.statSync(file).isFile())file=path.join(root,'index.html');
  if(!fs.existsSync(file)){res.writeHead(503);res.end('Build the frontend first.');return;}
  res.setHeader('Content-Type',types[path.extname(file)]||'application/octet-stream');
  if(req.method==='HEAD')res.end();else fs.createReadStream(file).pipe(res);
}).listen(8080,'127.0.0.1',()=>console.log('Local site: http://localhost:8080'));
