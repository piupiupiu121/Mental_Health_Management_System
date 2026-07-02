import request from "@/api/index";

type ScaleItem = {
  scaleType: string;
  name: string;
  desc: string;
  target: string;
  questionCount: number;
};

/** 量表定义 */
export const SCALES: ScaleItem[] = [
  {
    scaleType: "PHQ-9",
    name: "PHQ-9 抑郁筛查量表",
    desc: "广泛用于筛查抑郁症状，包含9道题目，评估过去两周的情绪状态。",
    target: "适合所有人群自我筛查",
    questionCount: 9,
  },
  {
    scaleType: "GAD-7",
    name: "GAD-7 焦虑筛查量表",
    desc: "广泛用于筛查焦虑症状，包含7道题目，评估过去两周的焦虑水平。",
    target: "适合所有人群自我筛查",
    questionCount: 7,
  },
];

/** 获取量表题目列表 */
export function getQuestions(scaleType: string) {
  return request.get("/api/assessment/questions", { params: { scaleType } });
}

/** 提交测评 */
export function submitAssessment(data: {
  scaleType: string;
  answers: Array<Record<string, number>>;
  completionTime: number;
}) {
  return request.post("/api/assessment/submit", data);
}

/** 获取测评历史 */
export function getHistory(scaleType: string) {
  return request.get("/api/assessment/history", { params: { scaleType } });
}

/** 获取最近一次测评记录 */
export function getLatestAssessment() {
  return request.get("/api/assessment/latest");
}
