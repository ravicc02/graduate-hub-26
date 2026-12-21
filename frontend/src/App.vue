<script setup lang="ts">
import { ref, computed, watch, onMounted } from "vue";
import {
  Sun,
  Moon,
  ChevronDown,
  ChevronRight,
  Bell,
  Search,
  PanelLeft,
  Menu,
  RefreshCw,
  ArrowRight,
  LogOut,
  KeyRound,
  X,
  Eye,
  EyeOff,
  UserRound,
  LockKeyhole,
  LoaderCircle,
} from "lucide-vue-next";
import {
  ws,
  loading,
  failure,
  me,
  groups,
  modules,
  mod,
  rows,
  unread,
  todo,
  label,
  icon,
  user,
  offline,
} from "./stores/workspace";
import {
  busy,
  page,
  menu,
  popup,
  search,
  toast,
  undo,
  show,
  selected,
  focusRow,
} from "./stores/ui";
import { api } from "./api/http";
import { run, refresh } from "./services/workspaceActions";
import { roles } from "./config/navigation";
import { nav, current, go } from "./router/navigation";
import { matches } from "./utils/recordPresentation";
import Modal from "./components/BaseModal.vue";
import Home from "./views/HomeView.vue";
import Registry from "./features/records/RecordListView.vue";
import Forms from "./features/records/RecordForm.vue";
import Detail from "./features/records/RecordDetail.vue";
import AccountsView from "./views/AccountsView.vue";
import TimetableView from "./views/TimetableView.vue";
import MessagesView from "./views/MessagesView.vue";
import StatisticsView from "./views/StatisticsView.vue";
import Tools from "./features/records/RecordTools.vue";
const account = ref(""),
  password = ref(""),
  visible = ref(false),
  old = ref(""),
  changed = ref(""),
  expanded = ref(""),
  collapsed = ref(false),
  loginError = ref("");
const dark = ref(
  localStorage.theme
    ? localStorage.theme === "dark"
    : matchMedia("(prefers-color-scheme:dark)").matches,
);
watch(
  dark,
  (v) => {
    document.documentElement.dataset.theme = v ? "dark" : "light";
    localStorage.theme = document.documentElement.dataset.theme;
  },
  { immediate: true },
);
watch(
  [page, ws],
  () => {
    expanded.value = current.value?.group || "";
  },
  { immediate: true },
);
function openSearch() {
  if (!ws.value || popup.value) return;
  search.value = "";
  show("search");
}
window.addEventListener("keydown", (e) => {
  if ((e.ctrlKey || e.metaKey) && e.key === "k") {
    e.preventDefault();
    openSearch();
  }
  if (e.key === "Escape") menu.value = false;
});
onMounted(refresh);
async function signIn() {
  busy.value = true;
  loginError.value = "";
  try {
    const token = await api("oauth2/token", { login: account.value, password: password.value });
    localStorage.accessToken = token.accessToken;
    password.value = "";
    await refresh();
    go("home");
  } catch (e) {
    loginError.value = (e as Error).message;
  } finally {
    busy.value = false;
  }
}
function reset() {
  menu.value = false;
  ws.value = undefined;
  changed.value = old.value = "";
  go("home");
}
function clearAccessToken() {
  localStorage.removeItem("accessToken");
}
const results = computed(() =>
  [...nav.value, ...modules.value.map((m) => m.key)].filter(
    (k) =>
      label(k).includes(search.value.trim()) ||
      mod(k)?.group.includes(search.value.trim()),
  ),
);
</script>
<template>
  <div v-if="loading" class="loading">
    <LoaderCircle class="spin" /> 正在加载研舟工作台…
  </div>
  <div v-else-if="!ws" class="login">
    <section class="intro">
      <div class="brand">
        <img src="/logo.svg" alt="" />研舟 <span>研究生管理系统</span>
      </div>
      <div>
        <small>YANZHOU &nbsp; / &nbsp; GRADUATE SERVICES</small>
        <h1>从入学到毕业，<br />每一步都有方向。</h1>
        <p>招生、培养、学位与校园服务，一站办理。</p>
      </div>
      <img class="scene" src="/campus.svg" alt="" />
    </section>
    <section class="entry">
      <button class="icon mode" @click="dark = !dark" aria-label="切换主题">
        <Sun v-if="dark" /><Moon v-else />
      </button>
      <form @submit.prevent="signIn">
        <div class="brand mobile"><img src="/logo.svg" alt="" />研舟</div>
        <h1>欢迎登录</h1>
        <p>使用学校分配的账号访问研究生管理系统</p>
        <label
          >账号<span class="control"
            ><UserRound /><input
              v-model.trim="account"
              required
              autocomplete="username"
              placeholder="请输入账号" /></span></label
        ><label
          >密码<span class="control"
            ><LockKeyhole /><input
              v-model="password"
              required
              :type="visible ? 'text' : 'password'"
              autocomplete="current-password"
              placeholder="请输入密码" /><button
              class="icon"
              type="button"
              @click="visible = !visible"
              aria-label="显示或隐藏密码"
            >
              <EyeOff v-if="visible" /><Eye v-else /></button></span
        ></label>
        <div v-if="loginError || failure" class="error" role="alert">
          {{ loginError || failure }}
        </div>
        <button class="primary" :disabled="busy">
          {{ busy ? "正在登录…" : "登 录" }} <ArrowRight />
        </button>
      </form>
    </section>
  </div>
  <template v-else
    ><div class="layout" :class="{ collapsed, drawer: menu }">
      <div v-if="menu" class="scrim" @click="menu = false"></div>
      <aside>
        <div class="brand">
          <img src="/logo.svg" alt="" />
          <div>研舟<small>研究生管理系统</small></div>
          <button
            class="icon mobile"
            aria-label="关闭菜单"
            @click="menu = false"
          >
            <X />
          </button>
        </div>
        <nav aria-label="主导航">
          <template
            v-for="k in nav.filter((k) => !['messages', 'users'].includes(k))"
            :key="k"
            ><button
              :class="{ active: k === page }"
              :title="label(k)"
              @click="go(k)"
            >
              <component :is="icon(k)" /><span>{{ label(k) }}</span
              ><b v-if="k === 'todo' && todo.length">{{ todo.length }}</b>
            </button></template
          >
          <small v-if="groups.length">业务管理</small
          ><template v-for="g in groups" :key="g"
            ><button
              :class="{ branch: current?.group === g }"
              :title="g"
              :aria-expanded="expanded === g"
              @click="
                collapsed = false;
                expanded = expanded === g ? '' : g;
              "
            >
              <component :is="icon(g)" /><span>{{ g }}</span
              ><ChevronDown class="chevron" :class="{ rot: expanded !== g }" />
            </button>
            <div class="subnav" v-if="expanded === g">
              <button
                v-for="m in modules.filter((m) => m.group === g)"
                :key="m.key"
                :class="{ active: page === m.key }"
                @click="go(m.key)"
              >
                {{ m.name }}
              </button>
            </div></template
          >
          <button
            v-if="nav.includes('users')"
            :class="{ active: page === 'users' }"
            title="账号管理"
            @click="go('users')"
          >
            <component :is="icon('users')" /><span>账号管理</span>
          </button>
        </nav>
        <button class="profile" title="账号设置" @click="show('profile')">
          <span class="avatar">{{ me.name[0] }}</span>
          <div>
            {{ me.name }}<small>{{ me.department || roles[me.role] }}</small>
          </div>
          <ChevronDown />
        </button>
      </aside>
      <div class="workspace">
        <div class="top">
          <button
            class="icon mobile"
            aria-label="展开菜单"
            @click="menu = true"
          >
            <Menu /></button
          ><button
            class="icon desktop"
            aria-label="折叠导航"
            @click="collapsed = !collapsed"
          >
            <PanelLeft /></button
          ><span class="crumb desktop">{{ current?.group || "个人空间" }}</span
          ><ChevronRight class="desktop" /><strong>{{ label(page) }}</strong>
          <div class="spacer"></div>
          <button class="searchBtn" aria-label="全局搜索" @click="openSearch">
            <Search /><span>搜索功能或记录</span><kbd>Ctrl K</kbd></button
          ><button
            class="icon desktop"
            title="刷新数据"
            aria-label="刷新数据"
            @click="run(() => refresh(), '已刷新', false)"
          >
            <RefreshCw :class="{ spin: busy }" /></button
          ><button
            class="icon"
            title="切换主题"
            aria-label="切换主题"
            @click="dark = !dark"
          >
            <Sun v-if="dark" /><Moon v-else /></button
          ><button
            class="icon"
            title="消息中心"
            aria-label="消息中心"
            @click="go('messages')"
          >
            <Bell /><i v-if="unread" class="dot"></i></button
          ><button
            class="avatar mobile"
            aria-label="账号设置"
            @click="show('profile')"
          >
            {{ me.name[0] }}
          </button>
        </div>
        <main :key="page">
          <div v-if="failure || offline" role="alert" class="error">
            {{ offline ? "已离线，当前显示上次加载的数据" : failure }}
            <button @click="refresh">重新连接</button>
          </div>
          <Home v-if="page === 'home'" /><Registry
            v-else-if="
              current || (['todo', 'mine'].includes(page) && nav.includes(page))
            "
          /><AccountsView
            v-else-if="page === 'users' && nav.includes(page)"
          /><MessagesView v-else-if="page === 'messages'" /><StatisticsView
            v-else-if="page === 'stats' && nav.includes(page)"
          /><TimetableView
            v-else-if="page === 'timetable' && nav.includes(page)"
          />
          <div v-else class="panel empty">
            页面不存在或没有访问权限<button @click="go('home')">
              返回工作台
            </button>
          </div>
        </main>
      </div>
      <Modal v-if="popup === 'search'" title="全局搜索"
        ><input
          autofocus
          type="search"
          v-model="search"
          placeholder="输入功能、姓名、学号或关键词"
          @keydown.enter="results[0] && go(results[0])"
        />
        <div class="results">
          <button v-for="k in results" :key="k" @click="go(k)">
            <component :is="icon(k)" />{{ label(k)
            }}<small>{{ mod(k)?.group }}</small></button
          ><button
            v-for="r in search
              ? rows.filter((r) => matches(r, search)).slice(0, 25)
              : []"
            :key="r.id"
            @click="show('detail', r)"
          >
            {{ label(r.kind) }} · {{ user(r.owner)
            }}<small>{{ r.updated }}</small>
          </button>
          <p v-if="!results.length && !rows.some((r) => matches(r, search))">
            没有匹配结果，请尝试其他关键词。
          </p>
        </div></Modal
      >
      <Modal v-else-if="popup === 'profile'" title="账号设置"
        ><h3>{{ me.name }} · {{ roles[me.role] }}</h3>
        <p>
          {{ me.login }}　{{ me.department }}
        </p>
        <button
          @click="
            old = changed = '';
            show('password');
          "
        >
          <KeyRound />修改密码</button
        ><template #actions
          ><button
            class="danger"
            @click="
              run(
                async () => {
                  await api('logout', {});
                  clearAccessToken();
                  reset();
                },
                '已退出登录',
                false,
              )
            "
          >
            <LogOut />退出登录
          </button></template
        ></Modal
      >
      <Modal v-else-if="popup === 'password'" title="修改密码"
        ><form
          id="pass"
          @submit.prevent="
            run(
              async () => {
                await api('password', { old, password: changed });
                reset();
              },
              '密码已修改，请重新登录',
              false,
            )
          "
        >
          <label
            >原密码<input
              type="password"
              v-model="old"
              required
              autocomplete="current-password" /></label
          ><label
            >新密码<input
              type="password"
              v-model="changed"
              minlength="8"
              required
              placeholder="至少 8 位"
              autocomplete="new-password"
          /></label>
        </form>
        <template #actions
          ><button class="primary" form="pass" :disabled="busy">
            确认修改
          </button></template
        ></Modal
      >
      <Forms v-else-if="popup === 'form' || popup === 'batchEdit'" /><Detail
        :key="focusRow?.id"
        v-else-if="popup === 'detail' || popup === 'review'"
      /><Tools v-else-if="popup" /></div
  ></template>
  <div class="toast" v-if="toast" role="status">
    {{ toast
    }}<button
      v-if="undo"
      @click="
        undo();
        toast = '';
      "
    >
      撤销
    </button>
  </div>
</template>
