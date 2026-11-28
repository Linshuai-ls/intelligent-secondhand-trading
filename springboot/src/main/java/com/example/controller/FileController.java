package com.example.controller;

import cn.hutool.core.lang.Dict;
import com.example.common.Result;
import com.example.entity.Account;
import com.example.exception.CustomException;
import com.example.guide.Access;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import javax.annotation.Resource;
import javax.servlet.http.*;
import javax.imageio.ImageIO;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.time.LocalDateTime;

/** 图片上传与读取。历史商品图片保留，用户只能删除本人上传的图片。 */
@RestController
@RequestMapping("/files")
public class FileController {
 @Value("${app.upload-dir:files}") private String uploadDir;
 @Value("${app.public-base-url:}") private String publicBase;
 @Resource private JdbcTemplate db;
 private Path root(){return Paths.get(uploadDir).toAbsolutePath().normalize();}
 private Path target(String name){if(!name.matches("[\\p{L}\\p{N}_.-]{1,160}")||name.contains(".."))throw new CustomException("400","图片名称无效");Path file=root().resolve(name).normalize();if(!file.startsWith(root()))throw new CustomException("400","图片路径无效");return file;}
 private String store(MultipartFile file,HttpServletRequest request){
  Account a=Access.account();
  if(file==null||file.isEmpty()||file.getSize()>10*1024*1024)throw new CustomException("400","请上传10MB以内的图片");
  String original=Objects.toString(file.getOriginalFilename(),"");int dot=original.lastIndexOf('.');String ext=dot<0?"":original.substring(dot+1).toLowerCase(Locale.ROOT);
  if(!Arrays.asList("jpg","jpeg","png","gif","webp").contains(ext))throw new CustomException("400","仅支持JPG、PNG、GIF或WebP图片");
  String name=UUID.randomUUID().toString().replace("-","")+"."+ext;Path saved=target(name);
  try {
   byte[] bytes=file.getBytes();
   if("webp".equals(ext)){if(bytes.length<12||!new String(bytes,0,4,"US-ASCII").equals("RIFF")||!new String(bytes,8,4,"US-ASCII").equals("WEBP"))throw new CustomException("400","图片内容无效");}
   else {java.awt.image.BufferedImage image=ImageIO.read(new ByteArrayInputStream(bytes));if(image==null||image.getWidth()>12000||image.getHeight()>12000)throw new CustomException("400","图片内容或尺寸无效");}
   Files.createDirectories(root());Files.write(saved,bytes,StandardOpenOption.CREATE_NEW);
   try {db.update("insert into app_upload(filename,account_type,account_id,created_at) values(?,?,?,?)",name,a.getRole(),a.getId(),LocalDateTime.now().toString());}catch(RuntimeException e){Files.deleteIfExists(saved);throw e;}
   String base=publicBase.trim();if(base.isEmpty())base=request.getScheme()+"://"+request.getHeader("Host");
   return base.replaceAll("/+$","")+"/files/"+name;
  }catch(IOException e){throw new CustomException("500","图片保存失败，请重试");}
 }
 @PostMapping("/upload") public Result upload(@RequestParam("file") MultipartFile file,HttpServletRequest request){return Result.success(store(file,request));}
 @PostMapping("/editor/upload") public Dict editor(@RequestParam("file") MultipartFile file,HttpServletRequest request){return Dict.create().set("errno",0).set("data",Collections.singletonList(Dict.create().set("url",store(file,request))));}
 @GetMapping("/{name}") public void read(@PathVariable String name,HttpServletResponse response) throws IOException {
  Path file=target(name);if(!Files.isRegularFile(file)){response.sendError(404);return;}
  String ext=name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
  Map<String,String> types=new HashMap<>();types.put("jpg","image/jpeg");types.put("jpeg","image/jpeg");types.put("png","image/png");types.put("gif","image/gif");types.put("webp","image/webp");
  if(!types.containsKey(ext)){response.sendError(404);return;}
  response.setContentType(types.get(ext));response.setHeader("X-Content-Type-Options","nosniff");response.setHeader("Cache-Control","public, max-age=86400");Files.copy(file,response.getOutputStream());
 }
 @DeleteMapping("/{name}") public Result delete(@PathVariable String name) throws IOException {
  Account a=Access.account();Path file=target(name);
  if(db.queryForObject("select count(*) from app_upload where filename=? and account_type=? and account_id=?",Integer.class,name,a.getRole(),a.getId())==0)throw new CustomException("403","只能删除自己上传的图片");
  if(db.queryForObject("select count(*) from goods where img like ?",Integer.class,"%/files/"+name)>0)throw new CustomException("409","图片仍由商品使用，请先更换商品图片");
  Files.deleteIfExists(file);db.update("delete from app_upload where filename=?",name);return Result.success();
 }
}
