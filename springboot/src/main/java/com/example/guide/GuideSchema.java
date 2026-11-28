package com.example.guide;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;
import javax.sql.DataSource;

/** 同时兼容已有本地 application.yml，无需手工覆盖数据库配置。 */
@Component
public class GuideSchema implements ApplicationRunner {
    @Resource private DataSource dataSource;
    @Override public void run(ApplicationArguments args) {
        new ResourceDatabasePopulator(new ClassPathResource("db/guide.sql")).execute(dataSource);
        try(java.sql.Connection connection=dataSource.getConnection()) {
            boolean found=false;
            try(java.sql.ResultSet cols=connection.getMetaData().getColumns(connection.getCatalog(),null,"goods","archived")) {
                while(cols.next())if("archived".equalsIgnoreCase(cols.getString("COLUMN_NAME")))found=true;
            }
            if(!found)try(java.sql.Statement statement=connection.createStatement()) {
                statement.execute("ALTER TABLE goods ADD COLUMN archived INT NOT NULL DEFAULT 0");
            }
        }catch(java.sql.SQLException e){throw new IllegalStateException("商品归档字段迁移失败",e);}
        try (java.sql.Connection connection=dataSource.getConnection()) {
            boolean found=false;
            try(java.sql.ResultSet cols=connection.getMetaData().getColumns(connection.getCatalog(),null,"guide_session","archived")) {
                while(cols.next())if("archived".equalsIgnoreCase(cols.getString("COLUMN_NAME")))found=true;
            }
            if(!found)try(java.sql.Statement statement=connection.createStatement()) {
                statement.execute("ALTER TABLE guide_session ADD COLUMN archived INT NOT NULL DEFAULT 0");
            }
        } catch(java.sql.SQLException e) {throw new IllegalStateException("需求归档字段迁移失败",e);}
        // 对已经初始化的本机库做增量迁移，保留旧付款记录。
        try (java.sql.Connection connection = dataSource.getConnection()) {
            boolean found = false;
            try (java.sql.ResultSet columns = connection.getMetaData().getColumns(connection.getCatalog(), null, "local_payment", "payment_method")) {
                while (columns.next()) if ("local_payment".equalsIgnoreCase(columns.getString("TABLE_NAME")) && "payment_method".equalsIgnoreCase(columns.getString("COLUMN_NAME"))) found = true;
            }
            if (!found) try (java.sql.Statement statement = connection.createStatement()) {
                statement.execute("ALTER TABLE local_payment ADD COLUMN payment_method VARCHAR(16) DEFAULT NULL");
            }
        } catch (java.sql.SQLException e) { throw new IllegalStateException("支付方式字段迁移失败", e); }
    }
}
