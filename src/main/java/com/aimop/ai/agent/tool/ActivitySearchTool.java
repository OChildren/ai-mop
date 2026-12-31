package com.aimop.ai.agent.tool;

import com.aimop.common.result.PageResult;
import com.aimop.dto.ActivityQueryDTO;
import com.aimop.entity.Activity;
import com.aimop.enums.ActivityStatus;
import com.aimop.enums.ActivityType;
import com.aimop.service.ActivityService;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class ActivitySearchTool implements AgentTool {

    private static final int PAGE_SIZE = 5;

    private final ActivityService activityService;

    public ActivitySearchTool(ActivityService activityService) {
        this.activityService = activityService;
    }

    @Override
    public String name() {
        return "activity_search";
    }

    @Override
    public String description() {
        return "按名称关键字查询营销活动列表，返回活动id、名称、类型、状态、起止时间、总库存。"
                + "当用户询问活动信息、活动是否在进行、活动库存/时间时使用本工具查真实数据，不要自己编造活动。";
    }

    @Override
    public String parametersSchema() {
        return """
                {"type":"object","properties":{
                  "activityName":{"type":"string","description":"活动名称关键字（模糊匹配），不传则查全部"},
                  "status":{"type":"integer","description":"活动状态筛选，可选：0草稿 1待审批 2已通过 3已驳回 4进行中 5已下线"}
                }}
                """;
    }

    @Override
    public String execute(Map<String, Object> args) {
        if (args == null) {
            args = Map.of();
        }
        Object nameObj = args.get("activityName");
        String activityName = nameObj == null ? null : String.valueOf(nameObj);

        Object statusObj = args.get("status");
        Integer status = null;
        if (statusObj != null) {
            if (!(statusObj instanceof Integer s)) {
                return "参数错误：status 必须是数字(0-5)";
            }
            status = s;
        }

        ActivityQueryDTO dto = new ActivityQueryDTO();
        dto.setPageNum(1);
        dto.setPageSize(PAGE_SIZE);
        dto.setActivityName(activityName);
        dto.setStatus(status);
        try {
            PageResult<Activity> page = activityService.page(dto);
            List<Activity> records = page.getRecords();
            if (records == null || records.isEmpty()) {
                return "未查询到相关活动";
            }
            StringBuilder builder = new StringBuilder();
            int i = 1;
            for (Activity activity : records) {
                builder.append("第").append(i++).append("条：")
                        .append("id=").append(activity.getId())
                        .append(" 名称=").append(activity.getActivityName())
                        .append(" 类型=").append(ActivityType.activityName(activity.getActivityType()))
                        .append(" 状态=").append(ActivityStatus.of(activity.getStatus()).getMessage())
                        .append(" 时间=").append(activity.getStartTime()).append(" ~ ").append(activity.getEndTime())
                        .append(" 库存=").append(activity.getTotalStock())
                        .append("\n");
            }
            return builder.toString();
        } catch (Exception e) {
            return "查询活动失败：" + e.getMessage();
        }
    }

}
