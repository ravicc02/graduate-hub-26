<script setup lang="ts">
import { computed, ref, watch } from "vue";
import {
  Plus,
  Upload,
  Download,
  Printer,
  Search,
  ChevronLeft,
  ChevronRight,
  Trash2,
  Files,
  FolderDown,
  CalendarCheck,
  Settings2,
  SquarePen,
} from "lucide-vue-next";
import { current } from "../../router/navigation";
import {
  page,
  selected,
  filterText,
  show,
  edit,
  busy,
  formKey,
  focusRow,
} from "../../stores/ui";
import {
  me,
  label,
  user,
  mod,
  get,
  todo,
  mine,
  admin,
  valid,
} from "../../stores/workspace";
import { remove, batch, run } from "../../services/workspaceActions";
import { matches, display, stageName } from "../../utils/recordPresentation";
import { type Row } from "../../types/workspace";
import { sheet, archive, printRows } from "../../services/documentExports";
const m = current.value,
  k = page.value,
  student = me.value.role === "S",
  candidate = me.value.role === "C",
  admissionsOnly = new Set([
    "exam",
    "recheck",
    "candidate",
    "interview",
    "result",
    "offer",
    "offerFile",
    "quitOffer",
    "interviewFile",
    "quitInterview",
    "mail",
    "notice",
  ]),
  idx = ref(1),
  filter = ref(""),
  value = ref(""),
  state = ref(""),
  limit = ref(12),
  sort = ref(""),
  reverse = ref(false);
const source = computed(() =>
  m ? get(k) : k === "todo" ? todo.value : mine.value,
);
const fields = computed(
  () =>
    m?.fields.filter(
      (f) => !["sign", "file", "text", "template", "snapshot"].includes(f.type),
    ) || [],
);
const filters = computed(() =>
  m ? fields.value.map((f) => f.name) : ["业务类型", "当前环节"],
);
const cell = (r: Row, f: string) =>
  f === "业务类型"
    ? label(r.kind)
    : f === "当前环节"
      ? stageName(r)
      : r.data[f] || "";
const choices = computed(() =>
  Array.from(new Set(source.value.map((r) => cell(r, filter.value)))).filter(
    Boolean,
  ),
);
const list = computed(() => {
  let out = source.value.filter(
    (r) =>
      matches(r, filterText.value) &&
      (!value.value || cell(r, filter.value) === value.value) &&
      (!state.value ||
        (state.value === "漏排"
          ? !r.data.星期 || !r.data.教室 || !r.data.节次
          : state.value === r.state)),
  );
  if (sort.value)
    out.sort(
      (a, b) =>
        cell(a, sort.value).localeCompare(cell(b, sort.value), "zh-CN", {
          numeric: true,
        }) * (reverse.value ? -1 : 1),
    );
  return out;
});
const pages = computed(() =>
    Math.max(Math.ceil(list.value.length / limit.value), 1),
  ),
  visible = computed(() =>
    list.value.slice((idx.value - 1) * limit.value, idx.value * limit.value),
  ),
  chosen = computed(() =>
    selected.value.length ? selected.value : list.value,
  );
watch([filterText, value, state, limit], () => {
  idx.value = 1;
  selected.value = [];
});
watch(pages, (n) => (idx.value = Math.min(idx.value, n)));
function toggle() {
  if (
    visible.value.length &&
    visible.value.every((r) => selected.value.includes(r))
  )
    selected.value = selected.value.filter((r) => !visible.value.includes(r));
  else selected.value = [...new Set([...selected.value, ...visible.value])];
}
function tools(name: string) {
  formKey.value = k;
  focusRow.value = undefined;
  show(name);
}
const enroll = (r: Row) =>
  get("selection").find(
    (e) =>
      e.data.课程 === r.data.课程代码 &&
      ["待审核", "已通过", "已生效"].includes(e.state),
  );
const tips: Record<string, string> = {
  course: student
    ? "选择课程后由管理端确认，确认后自动加入我的课表。"
    : "留空时间和教室可进入自动排课，已安排的课程将保留。",
  snapshot: "按生成时的学籍数据导出，后续变更不影响已有快照。",
  evaluation: student
    ? "教学评价仅展示汇总结果，教师看不到你的身份。"
    : "到「数据统计」查看匿名评教汇总。",
  route: "可按请假天数分段设置流程。多条规则匹配时采用最近新增的一条。",
  send: "站内信保存即发送。短信和邮件需在详情中提交至已配置的网关。",
  certRule: "在证书发放页选择本规则，按批次同步名单和编制编号。",
  match: "学生可按志愿申请。管理员可指定学生与导师，或批量导入互选结果。",
  student: "未填写学号时按年级自动编号。勾选学生可生成学籍档案。",
  clearRule: "每个部门指定审核人员，按顺序从小到大逐级办理。",
  todo: "这里仅显示当前需要你审核的申请。",
};
const canCreate =
  ((!candidate || admissionsOnly.has(k)) &&
    m?.create &&
    !["snapshot", "evaluation"].includes(k)) ||
  (k === "evaluation" && student && m?.create);
</script>
<template>
  <div class="pageTitle">
    <div>
      <h1>{{ k === "course" && student ? "在线选课" : label(k) }}</h1>
      <p v-if="tips[k]">{{ tips[k] }}</p>
    </div>
    <div class="row">
      <button
        v-if="
          m?.create &&
          k !== 'snapshot' &&
          k !== 'evaluation' &&
          (m.manage || k === 'mark' || k === 'attendance')
        "
        @click="tools('import')"
      >
        <Upload />批量导入
      </button>
      <button
        v-if="admin && k === 'snapshot'"
        class="primary"
        :disabled="busy"
        @click="batch('snapshot')"
      >
        <Plus />生成快照
      </button>
      <button
        v-if="admin && k === 'course'"
        @click="batch('schedule')"
        :disabled="busy"
      >
        <CalendarCheck />自动排课
      </button>
      <button v-if="admin && k === 'certificate'" @click="tools('certificate')">
        同步名单与编号
      </button>
      <button v-if="canCreate" class="primary" @click="edit(k)">
        <Plus />{{
          m?.manage
            ? "新增记录"
            : k === "plan"
              ? "生成培养计划"
              : k === "evaluation"
                ? "提交评价"
                : "发起申请"
        }}
      </button>
      <button
        v-if="student && k === 'student' && mod('change')?.create"
        class="primary"
        @click="edit('change')"
      >
        申请变更
      </button>
      <button
        v-if="student && k === 'dorm' && mod('move')?.create"
        class="primary"
        @click="edit('move')"
      >
        申请调宿或退宿
      </button>
      <button v-if="k === 'mine'" class="primary" @click="show('catalog')">
        发起申请
      </button>
    </div>
  </div>
  <section class="panel registry">
    <div class="toolbar">
      <span class="control"
        ><Search /><input
          type="search"
          aria-label="搜索记录"
          v-model="filterText"
          placeholder="搜索姓名、编号或关键词" /></span
      ><select aria-label="筛选字段" v-model="filter" @change="value = ''">
        <option value="">分类筛选</option>
        <option v-for="f in filters">{{ f }}</option></select
      ><select v-if="filter" aria-label="筛选值" v-model="value">
        <option value="">全部{{ filter }}</option>
        <option v-for="v in choices" :value="v">{{ v }}</option></select
      ><select
        v-if="m?.flow || !m || k === 'course'"
        aria-label="状态"
        v-model="state"
      >
        <option value="">全部状态</option>
        <option v-if="k === 'course'">漏排</option>
        <option v-for="s in new Set(source.map((r) => r.state))">
          {{ s }}
        </option>
      </select>
      <div class="spacer"></div>
      <button
        v-if="admin && m && m.group !== '系统管理'"
        title="配置自定义字段"
        aria-label="配置自定义字段"
        @click="edit('fields', undefined, { 业务: k })"
      >
        <Settings2 /></button
      ><button :disabled="!chosen.length" @click="sheet(label(k), chosen)">
        <Download />导出</button
      ><button :disabled="!chosen.length" @click="printRows(chosen)">
        <Printer />打印</button
      ><button
        v-if="m"
        :disabled="!chosen.length || busy"
        @click="run(() => archive(chosen), '已生成压缩包', false)"
      >
        <FolderDown />材料归档
      </button>
    </div>
    <div v-if="selected.length" class="batch row">
      已选 {{ selected.length }} 条<button @click="selected = []">清空</button
      ><button v-if="selected.every((r) => r.review)" @click="show('review')">
        批量审核</button
      ><button
        v-if="m?.manage && selected.every((r) => r.edit)"
        @click="tools('batchEdit')"
      >
        批量编辑</button
      ><button
        v-if="k === 'student' && admin"
        @click="
          batch(
            'archive',
            undefined,
            selected.map((r) => r.id),
          )
        "
      >
        生成档案</button
      ><button
        v-if="m?.manage"
        class="danger"
        @click="remove(selected)"
        :disabled="busy"
      >
        删除
      </button>
    </div>
    <div v-if="list.length" class="tableWrap">
      <table>
        <thead>
          <tr>
            <th>
              <input
                type="checkbox"
                aria-label="选择本页"
                :checked="visible.every((r) => selected.includes(r))"
                @change="toggle"
              />
            </th>
            <template v-if="m"
              ><th v-for="f in fields.slice(0, 6)">
                <button
                  class="plain"
                  @click="
                    reverse = sort === f.name ? !reverse : false;
                    sort = f.name;
                  "
                >
                  {{ f.name
                  }}{{ sort === f.name ? (reverse ? " ↓" : " ↑") : "" }}
                </button>
              </th></template
            >
            <th v-else>业务类型</th>
            <th
              v-if="
                (!m || m.flow) &&
                !student &&
                !fields.some((f) => f.name === '账号')
              "
            >
              申请人
            </th>
            <th v-if="!m || m.flow">办理状态</th>
            <th v-if="k === 'course'">排课时间</th>
            <th>更新时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in visible" :key="r.id" @dblclick="show('detail', r)">
            <td>
              <input
                type="checkbox"
                v-model="selected"
                :value="r"
                :aria-label="`选择记录 ${r.id}`"
              />
            </td>
            <template v-if="m"
              ><td
                v-for="(f, i) in fields.slice(0, 6)"
                :title="display(f, r.data[f.name])"
              >
                <button v-if="!i" class="textBtn" @click="show('detail', r)">
                  {{ display(f, r.data[f.name]) }}</button><template v-else>{{
                  display(f, r.data[f.name])
                }}</template>
              </td></template
            >
            <td v-else>
              <button class="textBtn" @click="show('detail', r)">
                {{ label(r.kind) }}
              </button>
            </td>
            <td
              v-if="
                (!m || m.flow) &&
                !student &&
                !fields.some((f) => f.name === '账号')
              "
            >
              {{ user(r.owner) }}
            </td>
            <td v-if="!m || m.flow">
              <span class="badge" :data-state="r.state">{{
                r.state === "待审核" ? stageName(r) : r.state
              }}</span>
            </td>
            <td v-if="k === 'course'">
              {{
                r.data.星期 && r.data.节次
                  ? `${r.data.星期} ${r.data.节次} 节`
                  : "待排课"
              }}
            </td>
            <td>{{ r.updated.slice(0, 16) }}</td>
            <td>
              <div class="row">
                <button class="link" @click="show('detail', r)">
                  {{ r.review ? "审核" : "详情" }}</button><button
                  v-if="r.edit"
                  class="link"
                  @click="edit(r.kind, r)"
                >
                  编辑</button
                ><button
                  v-if="student && k === 'course' && mod('selection')?.create"
                  class="link"
                  :disabled="!!enroll(r)"
                  @click="
                    edit('selection', undefined, { 课程: r.data.课程代码 })
                  "
                >
                  {{
                    enroll(r)
                      ? enroll(r)?.state === "待审核"
                        ? "待确认"
                        : "已选"
                      : "选课"
                  }}</button
                ><button
                  v-if="m?.manage"
                  class="icon danger"
                  aria-label="删除"
                  @click="remove([r])"
                >
                  <Trash2 />
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <div v-else class="empty">
      <Files />{{
        source.length
          ? "没有符合要求的记录"
          : k === "todo"
            ? "已处理全部待办"
            : "暂无" + label(k) + "记录"
      }}<button
        v-if="source.length"
        @click="filterText = value = filter = state = ''"
      >
        清除筛选</button
      ><button v-else-if="canCreate" @click="edit(k)">添加第一条记录</button>
    </div>
    <div class="pager row">
      <small>共 {{ list.length }} 条</small>
      <div class="spacer"></div>
      <select aria-label="每页数量" v-model.number="limit">
        <option v-for="n in [12, 24, 50, 100]" :value="n">
          {{ n }} 条 / 页
        </option></select
      ><button aria-label="上一页" :disabled="idx === 1" @click="idx--">
        <ChevronLeft /></button
      >{{ idx }} / {{ pages
      }}<button aria-label="下一页" :disabled="idx === pages" @click="idx++">
        <ChevronRight />
      </button>
    </div>
  </section>
</template>
