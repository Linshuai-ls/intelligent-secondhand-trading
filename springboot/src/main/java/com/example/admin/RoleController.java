package com.example.admin;
import com.example.common.Result;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.util.Map;
@RestController
@RequestMapping("/admin/access")
public class RoleController {
 @Resource private RoleAccess access;
 @GetMapping("/me") public Result me(){com.example.guide.Access.admin();return Result.success(access.me());}
 @GetMapping("/roles") public Result roles(){return Result.success(access.roles());}
 @PostMapping("/roles") public Result save(@RequestBody Map<String,Object> body){access.save(body);return Result.success();}
 @DeleteMapping("/roles/{id}") public Result delete(@PathVariable int id){access.delete(id);return Result.success();}
 @GetMapping("/accounts") public Result accounts(){return Result.success(access.accounts());}
 @PutMapping("/accounts") public Result account(@RequestBody Map<String,Object> body){access.account(body);return Result.success();}
}
