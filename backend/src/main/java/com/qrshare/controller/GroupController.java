package com.qrshare.controller;
import com.qrshare.dto.GroupDtos;
import com.qrshare.security.UserPrincipal;
import com.qrshare.service.GroupService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
@RestController @RequestMapping("/api/groups")
public class GroupController {
    private final GroupService groupService;
    public GroupController(GroupService groupService) { this.groupService = groupService; }
    @GetMapping public List<GroupDtos.GroupSummary> myGroups(@AuthenticationPrincipal UserPrincipal me) { return groupService.listMyGroups(me); }
    @PostMapping public GroupDtos.GroupSummary create(@AuthenticationPrincipal UserPrincipal me, @Valid @RequestBody GroupDtos.CreateGroupRequest req) { return groupService.create(me, req); }
    @GetMapping("/{id}") public GroupDtos.GroupDetail detail(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id) { return groupService.detail(me, id); }
    @PutMapping("/{id}") public GroupDtos.GroupDetail update(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id, @Valid @RequestBody GroupDtos.UpdateGroupRequest req) { return groupService.update(me, id, req); }
    @DeleteMapping("/{id}") public Map<String, String> delete(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id) { groupService.delete(me, id); return Map.of("message", "群组已删除"); }
    @DeleteMapping("/{id}/members/{userId}") public GroupDtos.GroupDetail removeMember(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id, @PathVariable Long userId) { return groupService.removeMember(me, id, userId); }
    @PostMapping("/join") public GroupDtos.GroupSummary join(@AuthenticationPrincipal UserPrincipal me, @Valid @RequestBody GroupDtos.JoinGroupRequest req) { return groupService.join(me, req); }
}
