package com.customer.crm.api;

import com.customer.crm.CrmDatasets;
import com.lovrabet.ext.sdk.Api;
import com.lovrabet.ext.sdk.ApiException;
import com.lovrabet.ext.sdk.ApiField;
import com.lovrabet.ext.sdk.ApiHandler;
import com.lovrabet.ext.sdk.ApiRequest;
import com.lovrabet.ext.sdk.ApiResponse;
import com.lovrabet.ext.sdk.Context;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Creates a business opportunity and its initial visit record atomically within an explicit transaction.
 */
@Api(
        path = "/crm/opportunities/create-with-visit",
        method = "POST",
        summary = "创建商机并写入首次拜访记录",
        description = "在同一事务内原子创建商机与首次跟进拜访记录，支持 simulateError 模拟异常验证回滚",
        tags = {"crm", "opportunity"},
        requestBody = CreateOpportunityWithVisitApi.CreateOpportunityRequest.class
)
public class CreateOpportunityWithVisitApi implements ApiHandler {

    /**
     * Request payload for creating an opportunity together with its initial visit record.
     */
    public record CreateOpportunityRequest(
            @ApiField(description = "客户ID", required = true, example = "29")
            Long customerId,
            @ApiField(description = "负责员工ID（默认 28）", example = "28")
            Long employeeId,
            @ApiField(description = "商机名称（默认 新商机）", example = "年度续约商机")
            String opportunityName,
            @ApiField(description = "预计商机金额（默认 10000）", example = "50000")
            BigDecimal amount,
            @ApiField(description = "商机状态（默认 1）", example = "1")
            Integer status,
            @ApiField(description = "拜访记录备注（默认 首次商机跟进拜访）", example = "已完成首轮需求沟通")
            String visitNote,
            @ApiField(description = "拜访结果（默认 跟进中）", example = "跟进中")
            String visitResult,
            @ApiField(description = "拜访时间，格式 yyyy-MM-dd HH:mm:ss（默认当前时间）", example = "2026-12-22 10:00:00")
            String visitTime,
            @ApiField(description = "是否模拟异常以验证跨表事务回滚（默认 false）", example = "false")
            Boolean simulateError
    ) {
    }

    @Override
    public ApiResponse handle(ApiRequest req) throws Exception {
        CreateOpportunityRequest body = req.body(CreateOpportunityRequest.class);
        if (body == null || body.customerId() == null) {
            throw new ApiException(400, "INVALID_PARAM", "customerId is required");
        }

        Long customerId = body.customerId();
        Long employeeId = body.employeeId() != null ? body.employeeId() : 28L;
        String oppName = stringOrDefault(body.opportunityName(), "新商机");
        Object amount = body.amount() != null ? body.amount() : 10000;
        Integer status = body.status() != null ? body.status() : 1;
        String visitNote = stringOrDefault(body.visitNote(), "首次商机跟进拜访");
        String visitResult = stringOrDefault(body.visitResult(), "跟进中");
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String visitTime = stringOrDefault(body.visitTime(), now);
        boolean simulateError = Boolean.TRUE.equals(body.simulateError());

        Context.log().info("Creating opportunity with visit: customerId={}, employeeId={}, opportunityName={}, simulateError={}",
                customerId, employeeId, oppName, simulateError);

        Map<String, Object> result = Context.db().transaction(tx -> {
            Map<String, Object> oppPayload = new LinkedHashMap<>();
            oppPayload.put("customer_id", customerId);
            oppPayload.put("employee_id", employeeId);
            oppPayload.put("opportunity_name", oppName);
            oppPayload.put("amount", amount);
            oppPayload.put("status", status);
            oppPayload.put("gmt_create", now);
            oppPayload.put("gmt_modified", now);
            Map<String, Object> createdOpp = tx.dataset(CrmDatasets.BIZ_OPPORTUNITY).create(oppPayload);

            Map<String, Object> visitPayload = new LinkedHashMap<>();
            visitPayload.put("customer_id", customerId);
            visitPayload.put("employee_id", employeeId);
            visitPayload.put("visit_time", visitTime);
            visitPayload.put("visit_result", visitResult);
            visitPayload.put("is_deleted", 0);
            visitPayload.put("gmt_create", now);
            visitPayload.put("gmt_modified", now);
            if (createdOpp != null && createdOpp.get("opportunity_id") != null) {
                visitPayload.put("opportunity_id", createdOpp.get("opportunity_id"));
            }
            visitPayload.put("visit_note", visitNote);
            Map<String, Object> createdVisit = tx.dataset(CrmDatasets.VISIT_RECORD).create(visitPayload);

            Context.log().info("Created opportunity and visit inside tx={}: oppId={}, visitId={}",
                    tx.txId(),
                    createdOpp != null ? createdOpp.get("opportunity_id") : null,
                    createdVisit != null ? createdVisit.get("record_id") : null);

            if (simulateError) {
                Context.log().warn("Simulating exception to trigger rollback for tx={}", tx.txId());
                throw new ApiException(400, "SIMULATED_TX_ROLLBACK", "Simulated error to verify cross-dataset rollback");
            }

            Map<String, Object> txResult = new LinkedHashMap<>();
            txResult.put("opportunity", createdOpp);
            txResult.put("visit", createdVisit);
            return txResult;
        });

        return ApiResponse.ok(result);
    }

    private static String stringOrDefault(Object val, String fallback) {
        if (val == null) {
            return fallback;
        }
        String text = String.valueOf(val);
        return text.isBlank() ? fallback : text;
    }
}
