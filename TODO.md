# Report Hub 开发待办（TODO）

## 1. 《销售合同滚动统计报表》（`rpt_contract_scroll`）列补齐与三段对齐

- **涉及文件**：
  - `backend/src/main/java/com/reporthub/service/ContractScrollService.java`（`buildGroupHeaders`、`buildColumns`、`projectRow`、`buildSummaryRow`、`exportXlsx`）
  - `frontend/src/pages/ContractScrollReport.tsx`（如有列宽/样式/表头分组微调）
  - `frontend/src/pages/About.tsx`（报表列数说明）
  - `backend/src/main/java/com/reporthub/ai/AiToolExecutor.java`（同步暴露新列给智能问数）
- **当前状态**：**已立应收（期初 / 当月 / 期末）已完成开发、测试、合并 `main` 并发布上线（2026-12-18，commit `e589aae`）**；其余待评估列暂未改动，待后续确认后继续迭代。

### 已完成记录（2026-12-18 · commit `e589aae`）

- **功能内容**：为《销售合同滚动统计报表》（`rpt_contract_scroll`）在「期初数据」「当月经营数据」「期末数据」三段新增 **已立应收** 列，可见列由 42 列扩展为 **45 列**（`base: 10` / `open: 10` / `cur: 9` / `end: 15` / `tail: 1`）。
- **数据来源与统计口径**：
  - 复用现有 U9C 镀锌应收单行数据集 `ds_u9c_arbill_galv`（未新增 U9 接口）。
  - 仅统计已核准/已审核单据：`ContractScrollService.isApprovedArDocStatus(ARBillHead.DocStatus)` 兼容 `已核准`、`已审核`、`核准`、`审核`、`2`、`Approved`（忽略大小写）；同时排除 `ARBillHead.SrcType == "收款转入"`。
  - 按 `ARBillHead.BusinessDate` 归属月份，取含税金额 `AROCMoney.TotalMoney`。
  - 月度滚动与基线：`2026-10` 期初基线沿用 `baseArAccrued = max(openInvoice, preOctArAccrued)`；
    - 期初 `open_ar_amt`（已立应收）= `baseArAccrued + prevArAccrued`
    - 当月 `cur_ar_amt`（已立应收）= `cur.arAccrued`
    - 期末 `end_ar_cum`（累计已立应收）= `baseArAccrued + prevArAccrued + cur.arAccrued`
  - 期末 `end_ship_no_ar_amt`（已发货未做应收单的金额）同步按已核准口径 `end_ar_cum` 计算：`colAI > 0.01 ? max(0, colAI - endArCum) : 0`。
- **同步联动修改**：
  - `ContractScrollService.java`：新增 `isApprovedArDocStatus`、`open_ar_amt` / `cur_ar_amt` / `end_ar_cum` 列定义与投影、`buildGroupHeaders` 列跨度（10/10/9/15/1）、`buildSummaryRow` 底部合计行，`exportXlsx` 自动兼容 45 列导出。
  - `AiToolExecutor.java`：`query_contract_scroll` 明细新增 `open_ar_amt_yuan` / `cur_ar_amt_yuan` / `end_ar_cum_yuan`，汇总新增 `cur_ar_amt_yuan` / `end_ar_cum_yuan`，`sortBy` 枚举新增 `cur_ar_amt`。
  - `ContractScrollServiceTest.java`：新增 3 个单测覆盖应收单状态过滤、45 列结构、跨月滚动、合计行与 Excel 导出（后端 19/19 单测通过）。
  - `frontend/src/pages/About.tsx`：报表列数说明由 `42 列` 更新为 `45 列`（`npm run build` 通过）。
- **上线验证**：
  - 已推送至 `origin/main`（`e589aae`）。
  - 生产环境 `/opt/report_hub` 已拉取并执行 `docker compose up -d --build`（保留 `pgdata`），`report-hub-api`（healthy）与 `report-hub-web`（`:15173`）重建正常，`/api/health` 返回 `{"ok":true,"service":"report-hub-api"}`。

### 待评估 / 补齐的列清单

#### A. 期初与期末都有，但「当月经营」缺失的列
- [ ] **当月白件发货计算合同额**（如 `cur_ship_contract_amt`）：`cur_white_ship × unit_price`（对应期初 `open_ship_contract_amt`、期末 `end_ship_contract_amt`）
- [ ] **当月开票未回款金额**（如 `cur_inv_unpaid_amt`）：`cur_inv_amt - cur_pay_amt`（对应期初 `open_inv_unpaid_amt`、期末 `end_inv_unpaid_amt`）
- [ ] **当月净增总欠款金额**（如 `cur_total_debt_delta`）：`end_total_debt - open_total_debt`（或 `cur_white_net × unit_price + 当月发货合同额 - cur_pay_amt`，对应期初 `open_total_debt`、期末 `end_total_debt`）

#### B. 期末有，但「当月经营」缺失的列
- [x] **已立应收（期初 / 当月 / 期末）**：已新增 `open_ar_amt`（已立应收）、`cur_ar_amt`（已立应收）、`end_ar_cum`（累计已立应收），仅统计 U9 `ds_u9c_arbill_galv` 已核准/已审核应收单（按 `BusinessDate` 归属、排除收款转入）
- [ ] **当月已发货未做应收单金额**（可选）：当前期末已有 `end_ship_no_ar_amt`
- [ ] **当月白件线上暂存计算合同额**（可选）：`cur_white_net × unit_price`（对应期末 `end_white_stock_amt`）

#### C. 期初与期末不对称 / 口径差异
- [ ] **未开票口径统一**：
  - 期初当前为「剩余未开票金额」（`open_uninv_amt = est_amount - open_inv_amt`）
  - 期末当前为「已发货未开票金额」（`end_ship_uninv_amt = end_ship_contract_amt - end_inv_cum`）
  - 需确认是否双方补齐同一口径，或保留现有口径差异
- [ ] **期初累计项与库存金额（可选）**：
  - 期初未展示 `黑件累计来料`、`黑件累计出库`、`白件累计入库`（`contract_scroll_baselines` 与 `WorkingRow` 已有 `openBlackInCum` / `openBlackOutCum` / `openWhiteInCum`）
  - 期初未展示 `白件库存计算合同额`（对应期末 `end_white_stock_amt`）

### 后续改动时需同步检查
- [ ] `buildGroupHeaders()` 中 `open` / `cur` / `end` 的 `colSpan` 同步更新（当前为 `10 / 10 / 9 / 15 / 1`，共 45 列）
- [ ] `buildSummaryRow()` 中 `tonKeys` / `moneyKeys` 底部合计行同步纳入新增列
- [ ] `exportXlsx()` 双层表头合并、列宽与合计行导出验证
- [ ] `frontend/src/pages/About.tsx` 与 `AiToolExecutor.java` 同步更新列数与智能问数字段
- [ ] 注意 `scripts/deploy.sh` 发布前检查 `git status`
