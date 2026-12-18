<script setup lang="ts">
import { ref, computed, watch } from "vue";
import { Download } from "lucide-vue-next";
import { ws, me, get, label, user, valid, mod } from "../stores/workspace";
import type { Data, Row } from "../types/workspace";
import { csv } from "../services/documentExports";
const key = ref("student"),
  dim = ref("专业"),
  chart = ref("条形图"),
  groups = computed(
    () =>
      mod(key.value)
        ?.fields.filter(
          (f) =>
            ![
              "sign",
              "file",
              "text",
              "snapshot",
              "user",
              "teacher",
              "staff",
              "course",
              "room",
              "job",
              "award",
              "honor",
              "confirm",
              "kind",
            ].includes(f.type),
        )
        .map((f) => f.name) || [],
  );
watch(
  key,
  () =>
    (dim.value = groups.value.includes("报考专业")
      ? "报考专业"
      : groups.value.includes("专业")
        ? "专业"
        : groups.value[0] || ""),
);
const isAdmission = computed(() =>
  ["candidate", "exam", "recheck", "interview", "result", "offer"].includes(
    key.value,
  ),
);
const labelTitle = computed(() =>
  isAdmission.value ? admissionTitle.value : label(key.value),
);
const period = ref("全部年度");
const admissionDims = ["报考专业", "省份", "报考类别"];
const admissionTitle = computed(
  () =>
    `硕士招生${key.value === "exam" ? "初试成绩" : key.value === "result" ? "复试成绩" : "统计分析"} · ${dim.value}维度`,
);
const periods = computed(() => [
  "全部年度",
  ...new Set(
    get(key.value)
      .map((r) => r.data.年度)
      .filter(Boolean),
  ),
]);
const report = computed<Data[]>(() => {
  if (key.value === "evaluation")
    return ws.value!.evaluations.map((d) => ({ ...d, 教师: user(d.教师) }));
  if (key.value === "workload")
    return get("course")
      .filter((r) => me.value.role === "A" || r.data.教师 === me.value.login)
      .map(({ data: d }) => ({
        教师: user(d.教师),
        课程: d.课程名称,
        学期: d.学期,
        学时: d.学时,
        课金: (+d.学时 * Number(d.课金标准 || 0)).toFixed(2),
        绩效折算学时: (+d.学时 * Number(d.绩效系数 || 1)).toFixed(2),
      }));
  const by = new Map<string, Row[]>();
  for (const r of get(key.value)
    .filter(valid)
    .filter(
      (r) =>
        period.value === "全部年度" ||
        !r.data.年度 ||
        r.data.年度 === period.value,
    )) {
    const val = r.data[dim.value] || "未填写";
    if (!by.has(val)) by.set(val, []);
    by.get(val)!.push(r);
  }
  return [...by]
    .map(([v, items]) => {
      const out: Data = { [dim.value]: v, 数量: String(items.length) };
      const score: Data = { exam: "总分", result: "复试成绩", mark: "成绩" };
      if (score[key.value]) {
        const n = items.map((e) => Number(e.data[score[key.value]]));
        out.平均分 = (n.reduce((a, b) => a + b, 0) / n.length).toFixed(1);
        out.最高分 = String(Math.max(...n));
        out.最低分 = String(Math.min(...n));
      }
      return out;
    })
    .sort((a, b) => Number(b.数量) - Number(a.数量));
});
const max = computed(() =>
  Math.max(
    1,
    ...report.value.map((r) => Number(r.数量 || r.学时 || r.评价人数)),
  ),
);
</script>
<template>
  <div class="pageTitle">
    <h1>{{ isAdmission ? labelTitle : "数据统计" }}</h1>
    <button
      :disabled="!report.length"
      @click="csv(key === 'workload' ? '工作量' : label(key) + '统计', report)"
    >
      <Download />导出报表
    </button>
  </div>
  <section class="panel">
    <div class="row">
      <select v-model="key" aria-label="统计业务">
        <option
          v-for="k in [
            'student',
            'candidate',
            'exam',
            'result',
            'offer',
            'selection',
            'mark',
            'evaluation',
            'degree',
            'graduate',
            'achievement',
          ].filter((k) => mod(k))"
          :value="k"
        >
          {{ label(k) }}
        </option>
        <option value="workload">教学工作量与课金</option></select
      ><select
        v-if="!['evaluation', 'workload'].includes(key)"
        aria-label="统计维度"
        v-model="dim"
      >
        <option v-for="d in isAdmission ? admissionDims : groups">
          {{ d }}
        </option></select
      ><select v-if="isAdmission" v-model="period" aria-label="招生年度">
        <option v-for="y in periods">{{ y }}</option></select
      ><select v-model="chart" aria-label="图表类型">
        <option>条形图</option>
        <option>仅表格</option>
      </select>
    </div>
    <p v-if="key === 'evaluation'">
      评教只展示授课范围内的汇总分数，不公开评价人和原始意见。
    </p>
    <p v-else>
      按{{
        isAdmission
          ? "招生年度与报考维度统计人数及成绩"
          : "当前可见且已通过的业务数据汇总"
      }}。
    </p>
    <div v-if="report.length" class="tableWrap">
      <table>
        <thead>
          <tr>
            <th v-for="h in Object.keys(report[0])">{{ h }}</th>
            <th v-if="chart === '条形图'">
              {{
                key === "workload"
                  ? "学时"
                  : key === "evaluation"
                    ? "评价人数"
                    : "数量"
              }}分布
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in report">
            <td v-for="v in Object.values(r)">{{ v }}</td>
            <td v-if="chart === '条形图'">
              <div class="bar">
                <i
                  :style="{
                    width:
                      (Number(r.数量 || r.学时 || r.评价人数) / max) * 100 +
                      '%',
                  }"
                ></i>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <p class="empty" v-else>暂无可统计数据</p>
  </section>
</template>
