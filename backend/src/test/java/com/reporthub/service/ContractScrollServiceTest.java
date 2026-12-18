package com.reporthub.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.reporthub.domain.ContractScrollBaseline;
import com.reporthub.repo.ContractScrollBaselineRepo;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ContractScrollServiceTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void isApprovedArDocStatusAcceptsApprovedAndRejectsUnapproved() {
        assertTrue(ContractScrollService.isApprovedArDocStatus("已核准"));
        assertTrue(ContractScrollService.isApprovedArDocStatus("已审核"));
        assertTrue(ContractScrollService.isApprovedArDocStatus("核准"));
        assertTrue(ContractScrollService.isApprovedArDocStatus("审核"));
        assertTrue(ContractScrollService.isApprovedArDocStatus("2"));
        assertTrue(ContractScrollService.isApprovedArDocStatus("Approved"));
        assertTrue(ContractScrollService.isApprovedArDocStatus(" approved "));

        assertFalse(ContractScrollService.isApprovedArDocStatus("开立"));
        assertFalse(ContractScrollService.isApprovedArDocStatus("核准中"));
        assertFalse(ContractScrollService.isApprovedArDocStatus("审核中"));
        assertFalse(ContractScrollService.isApprovedArDocStatus("未审核"));
        assertFalse(ContractScrollService.isApprovedArDocStatus("作废"));
        assertFalse(ContractScrollService.isApprovedArDocStatus("1"));
        assertFalse(ContractScrollService.isApprovedArDocStatus(""));
        assertFalse(ContractScrollService.isApprovedArDocStatus("   "));
        assertFalse(ContractScrollService.isApprovedArDocStatus(null));
    }

    @Test
    void buildColumnsAndGroupHeadersIncludeOpeningCurrentAndClosingArColumns() {
        List<Map<String, Object>> groups = ContractScrollService.buildGroupHeaders("2026-11");
        assertEquals(5, groups.size());
        assertEquals(10, groups.get(0).get("colSpan")); // base
        assertEquals(10, groups.get(1).get("colSpan")); // open
        assertEquals(9, groups.get(2).get("colSpan"));  // cur
        assertEquals(15, groups.get(3).get("colSpan")); // end
        assertEquals(1, groups.get(4).get("colSpan"));  // tail

        List<Map<String, Object>> visibleCols = ContractScrollService.buildColumns("2026-11").stream()
                .filter(c -> !Boolean.TRUE.equals(c.get("hidden")))
                .toList();
        assertEquals(45, visibleCols.size());

        List<String> keys = visibleCols.stream().map(c -> String.valueOf(c.get("key"))).toList();
        assertEquals(keys.indexOf("open_inv_amt") - 1, keys.indexOf("open_ar_amt"));
        assertEquals(keys.indexOf("cur_inv_amt") - 1, keys.indexOf("cur_ar_amt"));
        assertEquals(keys.indexOf("end_inv_cum") - 1, keys.indexOf("end_ar_cum"));
    }

    @Test
    void computeViewAndExportXlsxFilterApprovedArAndRollOverAcrossMonths() throws Exception {
        ContractScrollBaselineRepo baselineRepo = mock(ContractScrollBaselineRepo.class);
        SyncStore syncStore = mock(SyncStore.class);
        QueryModeService queryModeService = mock(QueryModeService.class);
        ReportResultCache resultCache = mock(ReportResultCache.class);

        ContractScrollBaseline b = new ContractScrollBaseline();
        b.setId(1L);
        b.setRowKind("contract");
        b.setSeqNo(1);
        b.setContractNo("HT-2026-001");
        b.setCustomerName("测试客户有限公司");
        b.setProductName("钢结构");
        b.setItemCode("1104001-0001");
        b.setUnitPrice(1000.0);
        b.setEstTonnage(200.0);
        b.setEstAmount(200000.0);
        b.setOpenWhiteShipCum(100.0);
        b.setOpenInvoice(40000.0);
        b.setOpenPayment(20000.0);
        when(baselineRepo.findAllByOrderBySortOrderAscIdAsc()).thenReturn(List.of(b));

        when(queryModeService.mode()).thenReturn(QueryModeService.LOCAL);
        when(queryModeService.isLocal()).thenReturn(true);
        when(resultCache.key(anyString(), any(), anyString())).thenReturn("test-key");
        when(resultCache.getFresh(anyString())).thenReturn(null);
        when(resultCache.getOrLoad(anyString(), any())).thenAnswer(inv -> {
            java.util.function.Supplier<ReportResultCache.CachedResult> sup = inv.getArgument(1);
            return sup.get();
        });

        // 构造所有依赖数据集（非空避免回退上游接口）
        ObjectNode dummy = mapper.createObjectNode();
        when(syncStore.loadRaw(anyString())).thenReturn(List.of(dummy));

        ObjectNode shipOct = mapper.createObjectNode();
        shipOct.putObject("Ship").put("BusinessDate", "2026-10-15").put("DocNo", "SM202610001");
        shipOct.putObject("Project").put("Code", "HT-2026-001");
        shipOct.putObject("ItemInfo").put("ItemCode", "1104001-0001").put("ItemName", "钢结构白件");
        shipOct.put("ShipQtyTUAmount", 30.0);
        when(syncStore.loadRaw("ds_u9c_ship_l")).thenReturn(List.of(shipOct));

        List<ObjectNode> arRows = List.of(
                // 2026-09 已核准 50,000（高于 openInvoice 40,000 -> 2026-10 期初已立应收 = 50,000）
                arRow("AR-0901", "2026-09-20", "已核准", "出货单", "HT-2026-001", 50000.0, "INV-0901"),
                // 2026-09 开立 20,000（未核准，应排除）
                arRow("AR-0902", "2026-09-25", "开立", "出货单", "HT-2026-001", 20000.0, ""),
                // 2026-10 已核准 30,000（已开票）
                arRow("AR-1001", "2026-10-10", "已核准", "出货单", "HT-2026-001", 30000.0, "INV-1001"),
                // 2026-10 已审核 10,000（未开票，但已立应收）
                arRow("AR-1002", "2026-10-18", "已审核", "出货单", "HT-2026-001", 10000.0, ""),
                // 2026-10 核准中 15,000（未核准，应排除）
                arRow("AR-1003", "2026-10-20", "核准中", "出货单", "HT-2026-001", 15000.0, ""),
                // 2026-10 收款转入 5,000（SrcType 排除）
                arRow("AR-1004", "2026-10-22", "已核准", "收款转入", "HT-2026-001", 5000.0, ""),
                // 2026-11 Approved 25,000
                arRow("AR-1101", "2026-11-05", "Approved", "出货单", "HT-2026-001", 25000.0, "")
        );
        when(syncStore.loadRaw("ds_u9c_arbill_galv")).thenReturn(arRows);

        ContractScrollService svc = new ContractScrollService(
                baselineRepo, syncStore, null, null, null, null, null, queryModeService, resultCache);

        // 验证 2026-10
        ContractScrollService.ScrollReportView octView = svc.computeView(Map.of("month", "2026-10"), 1, 100);
        assertEquals(1, octView.rows().size());
        Map<String, Object> octRow = octView.rows().get(0);
        assertEquals(50000.0, ((Number) octRow.get("open_ar_amt")).doubleValue(), 0.01);
        assertEquals(40000.0, ((Number) octRow.get("cur_ar_amt")).doubleValue(), 0.01);
        assertEquals(90000.0, ((Number) octRow.get("end_ar_cum")).doubleValue(), 0.01);
        // 期末发货合同额 = (100 + 30) * 1000 = 130,000，已发货未做应收单 = 130,000 - 90,000 = 40,000
        assertEquals(40000.0, ((Number) octRow.get("end_ship_no_ar_amt")).doubleValue(), 0.01);
        assertEquals(50000.0, ((Number) octView.summaryRow().get("open_ar_amt")).doubleValue(), 0.01);
        assertEquals(40000.0, ((Number) octView.summaryRow().get("cur_ar_amt")).doubleValue(), 0.01);
        assertEquals(90000.0, ((Number) octView.summaryRow().get("end_ar_cum")).doubleValue(), 0.01);

        // 验证 2026-11 滚动衔接：11月期初 = 10月期末 = 90,000
        ContractScrollService.ScrollReportView novView = svc.computeView(Map.of("month", "2026-11"), 1, 100);
        Map<String, Object> novRow = novView.rows().get(0);
        assertEquals(90000.0, ((Number) novRow.get("open_ar_amt")).doubleValue(), 0.01);
        assertEquals(25000.0, ((Number) novRow.get("cur_ar_amt")).doubleValue(), 0.01);
        assertEquals(115000.0, ((Number) novRow.get("end_ar_cum")).doubleValue(), 0.01);
        assertEquals(15000.0, ((Number) novRow.get("end_ship_no_ar_amt")).doubleValue(), 0.01);

        // 验证 Excel 导出正常生成 45 列且包含新增表头
        byte[] xlsx = svc.exportXlsx(Map.of("month", "2026-11"));
        assertTrue(xlsx.length > 1000);
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            var sheet = wb.getSheetAt(0);
            assertEquals(45, sheet.getRow(2).getLastCellNum());
            assertEquals("已立应收", sheet.getRow(2).getCell(14).getStringCellValue());
            assertEquals("已立应收", sheet.getRow(2).getCell(26).getStringCellValue());
            assertEquals("累计已立应收", sheet.getRow(2).getCell(37).getStringCellValue());
        }
    }

    private ObjectNode arRow(String docNo, String bdate, String docStatus, String srcType,
                             String projCode, double totalMoney, String invoiceNum) {
        ObjectNode n = mapper.createObjectNode();
        ObjectNode head = n.putObject("ARBillHead");
        head.put("DocNo", docNo);
        head.put("BusinessDate", bdate);
        head.put("DocStatus", docStatus);
        head.put("SrcType", srcType);
        head.putObject("AccrueCust").putObject("Customer").put("Name", "测试客户有限公司");
        n.putObject("Project").put("Code", projCode);
        n.putObject("Item").put("ItemCode", "1104001-0001").put("ItemName", "钢结构白件");
        n.putObject("AROCMoney").put("TotalMoney", totalMoney);
        n.putObject("AROCMoneyBalance").put("TotalMoney", totalMoney);
        n.put("InvoiceNum", invoiceNum);
        return n;
    }
}
