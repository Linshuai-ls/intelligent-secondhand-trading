package com.example.admin;
import org.springframework.boot.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;
import javax.sql.DataSource;
@Component
public class AdminSchema implements ApplicationRunner {
 @Resource private DataSource dataSource;
 public void run(ApplicationArguments args){new ResourceDatabasePopulator(new ClassPathResource("db/admin.sql")).execute(dataSource);}
}
