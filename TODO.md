# Report Hub 开发待办（TODO）

## 1. 《销售合同滚动统计报表》（`rpt_contract_scroll`）列补齐与三段对齐

- **涉及文件**：
  - `backend/src/main/java/com/reporthub/service/ContractScrollService.java`（`buildGroupHeaders`、`buildColumns`、`projectRow`、`buildSummaryRow`、`exportXlsx`）
  - `frontend/src/pages/ContractScrollReport.tsx`（如有列宽/样式/表头分组微调）
  - `backend/src/main/java/com/reporthub/ai/AiToolExecutor.java`（如需同步暴露新列给智能问数）
- **状态**：待确认最终保留列后实施（暂未修改代码）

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

### 改动时需同步检查
- [ ] `buildGroupHeaders()` 中 `open` / `cur` / `end` 的 `colSpan` 同步更新
- [ ] `buildSummaryRow()` 中 `tonKeys` / `moneyKeys` 底部合计行同步纳入新增列
- [ ] `exportXlsx()` 双层表头合并、列宽与合计行导出验证
- [ ] 注意 `scripts/deploy.sh` 发布前检查 `git status`（若 `TODO.md` 仅本地保留可加入 `.gitignore`，或正常提交入库）
