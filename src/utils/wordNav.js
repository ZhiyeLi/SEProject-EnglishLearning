/**
 * 单词打卡相关页面的顶部导航项（5 个页面共享，避免逐份硬编码）。
 *
 * 首页那份导航与这里不同（含 Rank 等），不在此列。
 */
export function buildWordNav(activeLabel, router) {
  const push = (name) => () => router.push({ name }).catch(() => {});
  return [
    { label: "首页", onClick: push("Home"), isActive: activeLabel === "首页" },
    { label: "课程", onClick: push("Course"), isActive: activeLabel === "课程" },
    { label: "题库", onClick: push("QuestionBank"), isActive: activeLabel === "题库" },
    { label: "时间表", onClick: push("TimeTable"), isActive: activeLabel === "时间表" },
    { label: "单词打卡", onClick: () => {}, isActive: activeLabel === "单词打卡" },
    { label: "AI伴学", onClick: push("AiChat"), isActive: activeLabel === "AI伴学" },
  ];
}
