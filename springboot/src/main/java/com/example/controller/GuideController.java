package com.example.controller;

import com.example.common.Result;
import com.example.guide.*;
import com.example.guide.GuideModels.*;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.util.*;

@RestController
@RequestMapping("/guide")
public class GuideController {
    @Resource private GuideService guide;
    @Resource private ModelGateway model;
    public static class Text { public String text; }
    public static class Confirmation { public int version; public Demand demand; public String text; }
    public static class Facts { public int version; public Map<String,String> facts; }
    public static class Question { public String sessionId; public int goodsId; public String field; public String question; }
    public static class Answer { public String value; public boolean unknown; public int version; }
    @GetMapping("/config") public Result config() {
        Access.userId(); Map<String,Object> data = new LinkedHashMap<>();
        data.put("fields", GuideRules.ALL_FIELDS); data.put("baseFields",GuideRules.FIELDS); data.put("categoryFields",GuideRules.CATEGORY_FIELDS); data.put("options",GuideRules.OPTIONS); data.put("numericFields",GuideRules.NUMERIC); data.put("modelAvailable", model.available()); return Result.success(data);
    }
    @GetMapping("/sessions") public Result sessions() { return Result.success(guide.sessions()); }
    @PostMapping("/sessions") public Result create(@RequestBody Text body) { return Result.success(guide.create(body.text)); }
    @GetMapping("/sessions/{id}") public Result detail(@PathVariable String id) { return Result.success(guide.detail(id)); }
    @PostMapping("/sessions/{id}/draft") public Result draft(@PathVariable String id, @RequestBody Text body) { return Result.success(guide.draft(id, body.text)); }
    @PostMapping("/sessions/{id}/confirm") public Result confirm(@PathVariable String id, @RequestBody Confirmation body) { return Result.success(guide.confirm(id, body.version, body.demand, body.text)); }
    @PostMapping("/sessions/{id}/recommend") public Result recommend(@PathVariable String id) { return Result.success(guide.recommend(id)); }
    @GetMapping("/sessions/{id}/update-status") public Result updateStatus(@PathVariable String id) { return Result.success(guide.updateStatus(id)); }
    @PostMapping("/sessions/{id}/explanation") public Result explanation(@PathVariable String id,@RequestBody Question body) { return Result.success(guide.explanation(id,body.goodsId)); }
    @PostMapping("/sessions/{id}/questions") public Result questions(@PathVariable String id) { return Result.success(guide.questions(id)); }
    @GetMapping("/sessions/{id}/history") public Result history(@PathVariable String id) { return Result.success(guide.history(id)); }
    @GetMapping("/goods/{id}/facts") public Result profile(@PathVariable int id) { return Result.success(guide.profile(id)); }
    @PutMapping("/goods/{id}/facts") public Result facts(@PathVariable int id, @RequestBody Facts body) { return Result.success(guide.saveFacts(id, body.version, body.facts)); }
    @PostMapping("/inquiries") public Result inquire(@RequestBody Question body) { return Result.success(guide.inquire(body.sessionId, body.goodsId, body.field, body.question)); }
    @GetMapping("/inquiries") public Result inquiries(@RequestParam(defaultValue="false") boolean seller) { return Result.success(guide.inquiries(seller)); }
    @PostMapping("/inquiries/{id}/answer") public Result answer(@PathVariable String id, @RequestBody Answer body) { guide.answer(id, body.value, body.unknown, body.version); return Result.success(); }
}
