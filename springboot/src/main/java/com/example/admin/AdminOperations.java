package com.example.admin;

import com.example.guide.Access;
import com.example.exception.CustomException;
import cn.hutool.core.date.DateUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.Resource;
import java.util.*;

@Service
public class AdminOperations {
    @Resource private JdbcTemplate db;
    private String resource(String type) {
        if (!Arrays.asList("goods","posts","help").contains(type)) throw new CustomException("400","管理类型无效");
        return type;
    }
    private String clean(String value) { return value==null ? "" : value.trim(); }
    public Map<String,Object> page(String type,String keyword,String status,String category,String saleStatus,int page,int size) {
        Access.admin(); String table=resource(type); size=Math.max(1,Math.min(size,50));page=Math.max(1,page);
        StringBuilder where=new StringBuilder(" where 1=1"); List<Object> args=new ArrayList<>();
        if("goods".equals(table))where.append(" and t.archived=0");
        if(!clean(keyword).isEmpty()){where.append(" and t."+("goods".equals(table)?"name":"title")+" like ?");args.add("%"+clean(keyword)+"%");}
        if(!clean(status).isEmpty()){where.append(" and t.status=?");args.add(status);}
        if("goods".equals(table)) {
            if(!clean(category).isEmpty()){where.append(" and t.category=?");args.add(category);}
            if(!clean(saleStatus).isEmpty()){where.append(" and t.sale_status=?");args.add(saleStatus);}
        }
        Long count=db.queryForObject("select count(*) from "+table+" t"+where,Long.class,args.toArray());
        args.add(size);args.add((page-1)*size);
        List<Map<String,Object>> rows=db.queryForList("select t.*,u.name as publisher from "+table+" t left join user u on u.id=t.user_id"+where+" order by t.id desc limit ? offset ?",args.toArray());
        for(Map<String,Object> r:rows){if(r.get("content") instanceof String)r.put("content",com.example.utils.SafeHtml.clean((String)r.get("content")));}
        for(Map<String,Object> r:rows)r.put("review",db.queryForList("select l.*,a.name as operator from admin_review_log l left join admin a on a.id=l.operator_id where resource_type=? and resource_id=? order by l.id desc limit 1",type,r.get("id")));
        Map<String,Object> result=new LinkedHashMap<>(); result.put("list",rows);result.put("total",count);return result;
    }
    @Transactional
    public void review(String type,int id,String expected,String decision,String reason) {
        Access.admin();String table=resource(type);reason=clean(reason);
        if(!Arrays.asList("通过","拒绝").contains(decision))throw new CustomException("400","请选择审核结果");
        if(reason.length()>500 || ("拒绝".equals(decision)&&reason.isEmpty()))throw new CustomException("400","驳回时请填写原因，最多500字");
        List<Map<String,Object>> rows=db.queryForList("select * from "+table+" where id=? for update",id);
        if(rows.isEmpty())throw new CustomException("404","记录不存在");
        Map<String,Object> row=rows.get(0);String previous=String.valueOf(row.get("status"));
        if("goods".equals(table)&&Integer.valueOf(1).equals(row.get("archived")))throw new CustomException("409","商品已归档");
        if(!Objects.equals(previous,expected))throw new CustomException("409","审核状态已变化，请刷新后重试");
        if(previous.equals(decision))throw new CustomException("409","该记录已完成此审核操作");
        if("goods".equals(table)&&db.queryForObject("select count(*) from trade_reservation where goods_id=?",Integer.class,id)>0)throw new CustomException("409","商品有关联交易，暂不能改变审核状态");
        db.update("update "+table+" set status=? where id=?",decision,id);
        if("goods".equals(table))db.update("insert into goods_profile(goods_id,version,facts,updated_at) values(?,1,'{}',?) on duplicate key update version=version+1,updated_at=values(updated_at)",id,DateUtil.now());
        db.update("insert into admin_review_log(resource_type,resource_id,resource_title,previous_status,decision,reason,operator_id,created_at) values(?,?,?,?,?,?,?,?)",type,id,row.get("goods".equals(type)?"name":"title"),previous,decision,reason,Access.account().getId(),DateUtil.now());
    }
    public List<Map<String,Object>> reviews(String type,int id) {
        String table=resource(type);
        List<Map<String,Object>> owner=db.queryForList("select user_id from "+table+" where id=?",id);
        if(owner.isEmpty())throw new CustomException("404","记录不存在");
        if(!"ADMIN".equals(Access.account().getRole())&&!Objects.equals(((Number)owner.get(0).get("user_id")).intValue(),Access.account().getId()))Access.denied();
        return db.queryForList("select l.*,a.name as operator from admin_review_log l left join admin a on a.id=l.operator_id where resource_type=? and resource_id=? order by l.id desc limit 100",type,id);
    }
    public Map<String,Object> overview() {
        Access.admin(); Map<String,Object> r=new LinkedHashMap<>();
        r.put("goodsPending",db.queryForObject("select count(*) from goods where archived=0 and status='待审核'",Long.class));
        r.put("postsPending",db.queryForObject("select count(*) from posts where status='待审核'",Long.class));
        r.put("helpPending",db.queryForObject("select count(*) from help where status='待审核'",Long.class));
        r.put("feedbackPending",db.queryForObject("select count(*) from feedback where reply is null or trim(reply)=''",Long.class));
        r.put("goodsLive",db.queryForObject("select count(*) from goods where archived=0 and status='通过' and sale_status='上架'",Long.class));
        r.put("users",db.queryForObject("select count(*) from user",Long.class));
        r.put("orders",db.queryForList("select status,count(*) as count from orders group by status"));
        r.put("reviews",db.queryForList("select l.*,a.name as operator from admin_review_log l left join admin a on a.id=l.operator_id order by l.id desc limit 8"));
        return r;
    }
    public Map<String,Object> monitoring(String kind,String status,int page,int size) {
        Access.admin();size=Math.max(1,Math.min(size,50));page=Math.max(1,page);
        String select,table,where="";List<Object> args=new ArrayList<>();
        if("operations".equals(kind)) {select="t.*,a.name as operator";table="admin_operation_log t left join admin a on t.operator_id=a.id";}
        else if("model".equals(kind)) {select="t.id,t.operation,t.status,t.created_at,t.elapsed_ms,t.error_code";table="guide_call_log t";}
        else if("inquiries".equals(kind)) {select="t.id,t.question,t.field_name,t.status,t.answer,t.created_at,g.name as goods_name,b.name as buyer,s.name as seller";table="supplement_inquiry t left join goods g on g.id=t.goods_id left join user b on b.id=t.buyer_id left join user s on s.id=t.seller_id";}
        else throw new CustomException("400","查询类型无效");
        if(!clean(status).isEmpty()) {where=" where "+("operations".equals(kind)?"t.result_code":"t.status")+"=?";args.add(status);}
        Long count=db.queryForObject("select count(*) from "+table+where,Long.class,args.toArray());args.add(size);args.add((page-1)*size);
        List<Map<String,Object>> rows=db.queryForList("select "+select+" from "+table+where+" order by t.created_at desc,t.id desc limit ? offset ?",args.toArray());
        Map<String,Object> r=new LinkedHashMap<>();r.put("list",rows);r.put("total",count);return r;
    }

    public Map<String,Object> feedback(String keyword,String status,int page,int size) {
        Access.admin();size=Math.max(1,Math.min(size,50));page=Math.max(1,page);
        String where=" where 1=1";List<Object> args=new ArrayList<>();
        if(!clean(keyword).isEmpty()){where+=" and f.title like ?";args.add("%"+clean(keyword)+"%");}
        if("pending".equals(status))where+=" and (f.reply is null or trim(f.reply)='')";
        else if("replied".equals(status))where+=" and f.reply is not null and trim(f.reply)<>''";
        Long count=db.queryForObject("select count(*) from feedback f"+where,Long.class,args.toArray());args.add(size);args.add((page-1)*size);
        Map<String,Object> r=new LinkedHashMap<>();r.put("list",db.queryForList("select f.*,u.name as publisher from feedback f left join user u on f.user_id=u.id"+where+" order by f.id desc limit ? offset ?",args.toArray()));r.put("total",count);return r;
    }
}
