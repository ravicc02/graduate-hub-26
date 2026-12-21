<script setup lang="ts">
import { computed, ref } from "vue";
import {
  ArrowUpRight,
  CalendarDays,
  ChevronRight,
  Inbox,
  GraduationCap,
  BookOpen,
  UsersRound,
  CalendarCheck,
  ScrollText,
  Bell,
  ClipboardCheck,
  ArrowRight,
  CheckCheck,
  Settings2,
  Circle,
  CheckCircle2,
  Workflow,
} from "lucide-vue-next";
import {
  ws,
  me,
  get,
  todo,
  mine,
  unread,
  mod,
  label,
  icon,
  term,
  user,
  valid,
  modules,
} from "../stores/workspace";
import { roles } from "../config/navigation";
import { go, nav } from "../router/navigation";
import { show } from "../stores/ui";
const now = new Date(),
  hour = now.getHours(),
  greeting =
    hour < 6
      ? "凌晨好"
      : hour < 12
        ? "上午好"
        : hour < 14
          ? "中午好"
          : hour < 18
            ? "下午好"
            : "晚上好";
const who = me.value.role,
  reviewer = "ATP".includes(who),
  tab = ref("全部");
const list = computed(() => (reviewer ? todo.value : mine.value));
const tabs = computed(() => [
  "全部",
  ...new Set(list.value.map((r) => mod(r.kind)!.group)),
]);
const shown = computed(() =>
  list.value.filter(
    (r) => tab.value === "全部" || mod(r.kind)?.group === tab.value,
  ),
);
const cards = computed<[string, string, number | string, typeof Inbox][]>(
  () => {
    const first: [string, string, number, typeof Inbox] = reviewer
      ? ["todo", "待我审核", todo.value.length, Inbox]
      : [
          "mine",
          "进行中申请",
          mine.value.filter((r) => r.state === "待审核").length,
          ClipboardCheck,
        ];
    const last: [string, string, number, typeof Inbox] = [
      "messages",
      "未读消息",
      unread.value,
      Bell,
    ];
    if (who === "A" || who === "T")
      return [
        first,
        [
          "student",
          who === "A" ? "在读研究生" : "指导学生",
          get("student").filter(
            (r) =>
              r.data.状态 === "在读" &&
              (who === "A" || r.data.导师 === me.value.login),
          ).length,
          GraduationCap,
        ],
        [
          "course",
          who === "T" ? "我的授课" : "开设课程",
          get("course").filter(
            (r) => who === "A" || r.data.教师 === me.value.login,
          ).length,
          BookOpen,
        ],
        who === "A"
          ? ["tutor", "在册导师", get("tutor").length, UsersRound]
          : last,
      ];
    if (who === "S")
      return [
        first,
        [
          "timetable",
          "已选课程",
          get("selection").filter(valid).length,
          CalendarCheck,
        ],
        [
          "mark",
          "已修学分",
          get("mark")
            .filter((r) => valid(r) && Number(r.data.成绩) >= 60)
            .reduce(
              (a, r) =>
                a +
                Number(
                  get("course").find((c) => c.data.课程代码 === r.data.课程)
                    ?.data.学分 || 0,
                ),
              0,
            ),
          GraduationCap,
        ],
        last,
      ];
    if (who === "C")
      return [
        first,
        ["exam", "初试总分", get("exam")[0]?.data.总分 || "未发布", ScrollText],
        [
          "result",
          "复试结果",
          get("result")[0]?.data.结果 || "未发布",
          GraduationCap,
        ],
        last,
      ];
    return [first, last];
  },
);
const shortcuts: Record<string, string[]> = {
  A: ["student", "course", "candidate", "degree", "post", "stats"],
  S: ["course", "timetable", "mark", "plan", "leave", "scholarship"],
  T: ["timetable", "student", "mark", "adjust", "scheme", "tutor"],
  C: ["guide", "exam", "recheck", "interviewFile", "result", "offerFile"],
  P: ["todo", "messages"],
};
const quick = computed(() =>
  shortcuts[who].filter((k) => mod(k) || nav.value.includes(k)),
);
const setupSteps = computed(() => {
  if (who !== "A") return [];
  const hasValidRecord = (kind: string) => get(kind).some(valid);
  return [
    {
      key: "school",
      title: "完善学校信息",
      description: "维护学校名称、代码和招生联系方式。",
      target: "school",
      done: hasValidRecord("school"),
    },
    {
      key: "semester",
      title: "设置当前学期",
      description: "供排课、选课与学籍业务使用。",
      target: "semester",
      done: get("semester").some(
        (record) => valid(record) && record.data.状态 === "当前学期",
      ),
    },
    {
      key: "department",
      title: "维护组织部门",
      description: "录入学院和行政部门，关联专业及人员。",
      target: "department",
      done: hasValidRecord("department"),
    },
    {
      key: "major",
      title: "维护招生专业",
      description: "建立专业目录，供学籍和招生信息选择。",
      target: "major",
      done: hasValidRecord("major"),
    },
    {
      key: "facilities",
      title: "完善校区与教学场地",
      description: "录入校区、教学楼和可用教室。",
      target: "campus",
      done:
        hasValidRecord("campus") &&
        hasValidRecord("building") &&
        hasValidRecord("room"),
    },
    {
      key: "accounts",
      title: "开通业务账号",
      description: "按实际人员创建教师、学生、考生与专员账号。",
      target: "users",
      done: ws.value!.users.some((account) => account.login !== me.value.login),
    },
    {
      key: "permissions",
      title: "配置角色数据权限",
      description: "明确各角色可查看和维护的业务范围。",
      target: "access",
      done: hasValidRecord("access"),
    },
    {
      key: "workflow",
      title: "配置审核流程",
      description: "为需审批的业务设置审核人和办理顺序。",
      target: "route",
      done: hasValidRecord("route"),
    },
  ];
});
const incompleteSetupSteps = computed(() =>
  setupSteps.value.filter((step) => !step.done),
);
const lifecycle = [
  {
    group: "招生管理",
    title: "招生与录取",
    description: "简章、初复试、材料、拟录取与通知寄发",
    keys: ["guide", "exam", "interviewFile", "offer", "mail"],
  },
  {
    group: "学籍管理",
    title: "入学与学籍",
    description: "学生信息、注册、异动和学业档案",
    keys: ["student", "register", "change", "transfer", "archive"],
  },
  {
    group: "培养管理",
    title: "培养与教学",
    description: "培养方案、选课、排课、成绩与实践",
    keys: ["scheme", "course", "selection", "mark", "practice"],
  },
  {
    group: "论文管理",
    title: "论文全过程",
    description: "开题、中期、送审、答辩与论文归档",
    keys: ["proposal", "mid", "thesis", "defense", "duplicate"],
  },
  {
    group: "毕业与学位",
    title: "毕业与学位",
    description: "毕业资格、学位申请、上报与证书发放",
    keys: ["graduate", "degree", "report", "certificate"],
  },
  {
    group: "研工管理",
    title: "学生事务",
    description: "成果、奖助、请假、离返校与就业",
    keys: ["achievement", "scholarship", "leave", "travel", "employment"],
  },
];
const lifecycleCards = computed(() =>
  lifecycle
    .map((stage) => {
      const available = stage.keys.filter((key) => mod(key));
      const records = available.flatMap((key) => get(key));
      const reviewCount = records.filter((record) => record.review).length;
      const activeCount = records.filter((record) =>
        ["待审核", "已退回", "已通过", "已生效"].includes(record.state),
      ).length;
      const target =
        available.find(
          (key) =>
            (reviewer
              ? get(key).some((record) => record.review)
              : get(key).some(
                  (record) => record.submitter === me.value.login,
                )) || get(key).length,
        ) || available[0];
      return { ...stage, available, records, reviewCount, activeCount, target };
    })
    .filter((stage) => stage.available.length),
);
const lifecycleSummary = computed(() => ({
  modules: lifecycleCards.value.reduce(
    (sum, stage) => sum + stage.available.length,
    0,
  ),
  records: lifecycleCards.value.reduce(
    (sum, stage) => sum + stage.records.length,
    0,
  ),
  review: lifecycleCards.value.reduce(
    (sum, stage) => sum + stage.reviewCount,
    0,
  ),
}));
</script>
<template>
  <div class="hero">
    <div>
      <h1>{{ greeting }}，{{ me.name }}</h1>
      <p>
        <CalendarDays />{{
          now.toLocaleDateString("zh-CN", {
            month: "long",
            day: "numeric",
            weekday: "long",
          })
        }}<span v-if="term">{{ term }}</span>
      </p>
    </div>
  </div>
  <section
    v-if="incompleteSetupSteps.length"
    class="panel setupPanel"
    aria-labelledby="setup-title"
  >
    <div class="heading setupHeading">
      <div>
        <h2 id="setup-title">系统基础设置</h2>
        <p>按实际学校数据完成初始化，设置完成后清单会自动收起。</p>
      </div>
      <span class="setupProgress"
        >{{ setupSteps.length - incompleteSetupSteps.length }}/{{
          setupSteps.length
        }}
        已完成</span
      >
    </div>
    <div class="setupGrid">
      <button
        v-for="step in incompleteSetupSteps"
        :key="step.key"
        class="setupStep"
        @click="go(step.target)"
      >
        <Circle class="setupState" />
        <span class="setupCopy">
          <strong>{{ step.title }}</strong>
          <small>{{ step.description }}</small>
        </span>
        <ChevronRight class="setupArrow" />
      </button>
    </div>
  </section>
  <div class="metrics">
    <button
      v-for="([k, t, n, ic], i) in cards.filter(
        (c) => mod(c[0]) || nav.includes(c[0]),
      )"
      :key="k"
      class="panel"
      @click="go(k)"
    >
      <span class="tile" :class="'t' + i"><component :is="ic" /></span
      ><span
        >{{ t }}<strong>{{ n }}</strong></span
      ><ArrowUpRight />
    </button>
  </div>
  <section class="panel lifecyclePanel" aria-labelledby="lifecycle-title">
    <div class="heading lifecycleHeading">
      <div>
        <h2 id="lifecycle-title"><Workflow />研究生全周期</h2>
        <p>从招生到毕业的业务环节集中在一处，点击阶段可继续办理。</p>
      </div>
      <div class="lifecycleSummary">
        <span
          ><strong>{{ lifecycleSummary.modules }}</strong> 个业务</span
        >
        <span
          ><strong>{{ lifecycleSummary.records }}</strong> 条记录</span
        >
        <span v-if="lifecycleSummary.review"
          ><strong>{{ lifecycleSummary.review }}</strong> 条待办</span
        >
      </div>
    </div>
    <div class="lifecycleGrid">
      <button
        v-for="stage in lifecycleCards"
        :key="stage.group"
        class="lifecycleCard"
        @click="go(stage.target)"
      >
        <span class="lifecycleIcon"><component :is="icon(stage.group)" /></span>
        <span class="lifecycleCopy">
          <strong>{{ stage.title }}</strong>
          <small>{{ stage.description }}</small>
          <span class="lifecycleMeta">
            <span>{{ stage.available.length }} 个业务</span>
            <span>{{ stage.activeCount }} 条记录</span>
            <b v-if="stage.reviewCount">{{ stage.reviewCount }} 待处理</b>
          </span>
        </span>
        <CheckCircle2
          v-if="stage.activeCount && !stage.reviewCount"
          class="lifecycleState"
        />
        <Circle v-else class="lifecycleState" />
      </button>
    </div>
  </section>
  <div class="boards">
    <section class="panel tasks">
      <div class="heading">
        <h2>
          {{ reviewer ? "待办事项" : "我的申请" }} <b>{{ list.length }}</b>
        </h2>
        <button class="link" @click="go(reviewer ? 'todo' : 'mine')">
          查看全部<ChevronRight />
        </button>
      </div>
      <div class="tabs" v-if="tabs.length > 1">
        <button
          v-for="t in tabs"
          :key="t"
          :class="{ chosen: tab === t }"
          @click="tab = t"
        >
          {{ t }}
        </button>
      </div>
      <div v-if="!shown.length" class="empty">
        <CheckCheck />{{
          reviewer
            ? who === "A" && incompleteSetupSteps.length
              ? "完成上方基础设置后，待审批事项会显示在这里。"
              : "当前没有分配给您的待办事项。"
            : "还没有提交申请。"
        }}<button v-if="!reviewer" @click="show('catalog')">浏览业务</button>
      </div>
      <button
        class="task"
        v-for="r in shown.slice(0, 7)"
        :key="r.id"
        @click="show('detail', r)"
      >
        <span
          class="tile"
          :class="
            't' +
            (([
              '培养管理',
              '学籍管理',
              '研工管理',
              '招生管理',
              '论文管理',
              '毕业与学位',
            ].indexOf(mod(r.kind)!.group) +
              1) %
              6)
          "
          ><component :is="icon(r.kind)" /></span
        ><span class="grow"
          >{{ label(r.kind)
          }}<small
            >{{ reviewer ? user(r.owner) + "　·　" : ""
            }}{{ mod(r.kind)?.group }}</small
          ></span
        ><time>{{ r.updated.slice(5, 16) }}</time
        ><span class="badge" :data-state="r.state">{{ r.state }}</span
        ><ChevronRight />
      </button>
    </section>
    <div class="rightCol">
      <section class="panel">
        <div class="heading">
          <h2>快捷入口</h2>
          <button class="link" @click="show('catalog')">
            全部功能<ChevronRight />
          </button>
        </div>
        <div class="quick">
          <button v-for="(k, i) in quick" :key="k" @click="go(k)">
            <span class="tile" :class="'t' + i"
              ><component :is="icon(k)" /></span
            >{{ k === "course" && who === "S" ? "在线选课" : label(k) }}
          </button>
        </div>
        <div class="row" v-if="get('link').length">
          <a
            v-for="r in get('link')"
            :href="r.data.链接"
            target="_blank"
            rel="noopener noreferrer"
            >{{ r.data.名称 }} ↗</a
          >
        </div>
      </section>
      <section v-if="mod('post')" class="panel">
        <div class="heading">
          <h2>通知公告</h2>
          <button class="link" @click="go('post')">更多<ChevronRight /></button>
        </div>
        <button
          class="post"
          v-for="r in get('post').slice(0, 4)"
          :key="r.id"
          @click="show('detail', r)"
        >
          <span>{{ r.data.标题 }}</span><time>{{
            r.created.slice(5, 10)
          }}</time>
        </button>
        <p v-if="!get('post').length" class="empty">暂无公告</p>
      </section>
    </div>
  </div>
</template>
