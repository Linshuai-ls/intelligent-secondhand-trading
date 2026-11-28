package com.example.admin;
import com.example.common.Result;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
@RestController
@RequestMapping("/admin/ops")
public class AdminOperationsController {
 @Resource private AdminOperations ops;
 public static class Review { public String expectedStatus; public String decision; public String reason; }
 @GetMapping("/overview") public Result overview(){return Result.success(ops.overview());}
 @GetMapping("/resources/{type}") public Result page(@PathVariable String type,@RequestParam(defaultValue="") String keyword,@RequestParam(defaultValue="") String status,@RequestParam(defaultValue="") String category,@RequestParam(defaultValue="") String saleStatus,@RequestParam(defaultValue="1") int pageNum,@RequestParam(defaultValue="10") int pageSize){return Result.success(ops.page(type,keyword,status,category,saleStatus,pageNum,pageSize));}
 @PostMapping("/resources/{type}/{id}/review") public Result review(@PathVariable String type,@PathVariable int id,@RequestBody Review body){ops.review(type,id,body.expectedStatus,body.decision,body.reason);return Result.success();}
 @GetMapping("/monitor/{kind}") public Result monitor(@PathVariable String kind,@RequestParam(defaultValue="") String status,@RequestParam(defaultValue="1") int pageNum,@RequestParam(defaultValue="10") int pageSize){return Result.success(ops.monitoring(kind,status,pageNum,pageSize));}
 @GetMapping("/feedback") public Result feedback(@RequestParam(defaultValue="") String keyword,@RequestParam(defaultValue="") String status,@RequestParam(defaultValue="1") int pageNum,@RequestParam(defaultValue="10") int pageSize){return Result.success(ops.feedback(keyword,status,pageNum,pageSize));}
}
