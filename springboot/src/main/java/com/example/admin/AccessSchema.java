package com.example.admin;

import org.springframework.boot.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;
import javax.sql.DataSource;
import java.sql.*;

@Component
public class AccessSchema implements ApplicationRunner {
 @Resource private DataSource dataSource;
 @Resource private JdbcTemplate db;
 public void run(ApplicationArguments args) throws Exception {
  new ResourceDatabasePopulator(new ClassPathResource("db/access.sql")).execute(dataSource);
  if(db.queryForObject("select count(*) from app_role where code='SUPER_ADMIN'",Integer.class)==0)
   db.update("insert into app_role(code,name,permissions,builtin) values('SUPER_ADMIN','系统管理员','*',1)");
  if(db.queryForObject("select count(*) from app_role where code='MEMBER'",Integer.class)==0)
   db.update("insert into app_role(code,name,permissions,builtin) values('MEMBER','普通用户','',1)");
  db.update("insert into app_account_role(account_type,account_id,role_id) select 'ADMIN',a.id,r.id from admin a,app_role r where a.id=(select min(id) from admin) and r.code='SUPER_ADMIN' and not exists(select 1 from app_account_role x where x.account_type='ADMIN' and x.account_id=a.id and x.role_id=r.id)");
  db.update("insert into app_account_role(account_type,account_id,role_id) select 'USER',u.id,r.id from user u,app_role r where r.code='MEMBER' and not exists(select 1 from app_account_role x where x.account_type='USER' and x.account_id=u.id and x.role_id=r.id)");
  for(String table:new String[]{"user","admin"}){
   for(java.util.Map<String,Object> row:db.queryForList("select id,password from "+table)){
    String password=(String)row.get("password");
    if(password!=null&&!password.isEmpty()&&!com.example.utils.Passwords.encoded(password))
     db.update("update "+table+" set password=? where id=? and password=?",com.example.utils.Passwords.hash(password),row.get("id"),password);
   }
  }
  try(Connection c=dataSource.getConnection()) {
   boolean found=false;
   try(ResultSet rs=c.getMetaData().getColumns(c.getCatalog(),null,"address","is_default")){while(rs.next())found=true;}
   if(!found) {
    db.execute("alter table address add column is_default INT NOT NULL DEFAULT 0");
    db.update("update address set is_default=1 where id in (select x.id from (select min(id) as id from address group by user_id) x)");
   }
  }
 }
}
