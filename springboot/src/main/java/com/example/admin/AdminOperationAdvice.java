package com.example.admin;
import com.example.common.Result;
import com.example.entity.Account;
import org.springframework.core.MethodParameter;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;
import cn.hutool.core.date.DateUtil;
import javax.annotation.Resource;
@RestControllerAdvice
public class AdminOperationAdvice implements ResponseBodyAdvice<Object> {
 @Resource private JdbcTemplate db;
 public boolean supports(MethodParameter p,Class<? extends HttpMessageConverter<?>> c){return true;}
 public Object beforeBodyWrite(Object body,MethodParameter p,MediaType m,Class<? extends HttpMessageConverter<?>> c,ServerHttpRequest request,ServerHttpResponse response){
  if(request instanceof ServletServerHttpRequest && body instanceof Result && request.getMethod()!=HttpMethod.GET){
   Object a=((ServletServerHttpRequest)request).getServletRequest().getAttribute("authenticatedAccount");
   String path=request.getURI().getPath();
   if(a instanceof Account && "ADMIN".equals(((Account)a).getRole()) && !path.equals("/files/upload")){
    try {db.update("insert into admin_operation_log(operator_id,method,path,result_code,created_at) values(?,?,?,?,?)",((Account)a).getId(),request.getMethodValue(),path.substring(0,Math.min(path.length(),255)),((Result)body).getCode(),DateUtil.now());}
    catch(Exception e){org.slf4j.LoggerFactory.getLogger(getClass()).warn("管理操作日志写入失败");}
   }
  } return body;
 }
}
