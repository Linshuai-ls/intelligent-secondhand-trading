package com.example.admin;
import com.example.common.Result;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
@RestController
@RequestMapping("/reviews")
public class ReviewHistoryController {
 @Resource private AdminOperations ops;
 @GetMapping("/{type}/{id}") public Result history(@PathVariable String type,@PathVariable int id){return Result.success(ops.reviews(type,id));}
}
