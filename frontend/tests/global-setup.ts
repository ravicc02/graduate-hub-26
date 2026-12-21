import { request, type FullConfig, type APIRequestContext } from '@playwright/test';

export default async function prepareFixtures(config: FullConfig) {
  const base = config.projects[0].use.baseURL as string;
  const target = new URL(base);
  if (!['127.0.0.1', 'localhost'].includes(target.hostname) || target.port === '8260') {
    throw new Error('Business regression requires an isolated localhost test service on a port other than 8260.');
  }
  const password = process.env.TEST_ACCOUNT_PASSWORD;
  if (!password) throw new Error('Set TEST_ACCOUNT_PASSWORD to the isolated database initial password.');
  const login = await request.newContext({ baseURL: base + '/api/', extraHTTPHeaders: { 'X-Yanzhou': '1' } });
  const response = await login.post('oauth2/token', { data: { login: 'admin', password } });
  if (!response.ok()) throw new Error('Isolated database administrator authentication failed.');
  const token = (await response.json()).accessToken;
  await login.dispose();
  const api = await request.newContext({ baseURL: base + '/api/', extraHTTPHeaders: { 'X-Yanzhou': '1', Authorization: 'Bearer ' + token } });
  try {
    await seed(api, password);
  } finally {
    await api.dispose();
  }
}

async function seed(api: APIRequestContext, password: string) {
  const existing = await (await api.get('workspace')).json();
  const users = [
    ['teacher', '陈明远', 'T', '计算机学院'], ['tutor2', '沈青禾', 'T', '计算机学院'],
    ['student', '苏予安', 'S', '计算机学院'], ['s2', '吴昊', 'S', '计算机学院'], ['candidate', '李嘉言', 'C', ''],
    ['office0', '财务专员', 'P', '财务处'], ['office1', '保卫专员', 'P', '保卫处'],
    ['office2', '图书馆专员', 'P', '图书馆'], ['office3', '党办专员', 'P', '机关党办'],
  ].filter(([login]) => !existing.users.some((u: { login: string }) => u.login === login));
  if (users.length) await post(api, 'users', users.map(([login, name, role, department]) => ({ login, name, role, department, password })));
  const current = await (await api.get('workspace')).json();
  const records = current.rows as { kind: string; owner: string; data: Record<string, string> }[];
  const commands: { op: string; kind: string; data: Record<string, string> }[] = [];
  function add(kind: string, data: Record<string, string>, owner = 'admin', field?: string) {
    if (records.some(row => row.kind === kind && row.owner === owner && (!field || row.data[field] === data[field]))) return;
    commands.push({ op: 'save', kind, data: { ...data, _owner: owner } });
  }
  const year = new Date().getFullYear().toString();
  for (const [login, name] of [['student', '苏予安'], ['s2', '吴昊']]) {
    add('student', { 姓名: name, 账号: login, 学号: 'TEST-' + login, 专业: '计算机科学与技术', 学院: '计算机学院', 年级: String(Number(year) - 2), 学生类型: '学术型', 状态: '在读', 学位状态: '未申请', 导师: 'teacher', 预计毕业年份: year }, login);
  }
  add('campus', { 校区名称: '滨江校区' });
  add('building', { 教学楼: '明理楼', 校区: '滨江校区', 楼层数: '6' });
  for (const room of ['明理楼 401', '明理楼 302']) add('room', { 教室: room, 教学楼: '明理楼', 容量: '60', 可排课: '是' }, 'admin', '教室');
  for (const [i, dept] of ['财务处', '保卫处', '图书馆', '机关党办'].entries()) add('clearRule', { 部门: dept, 审核人员: 'office' + i, 顺序: String(i + 1) }, 'admin', '部门');
  add('candidate', { 姓名: '李嘉言', 账号: 'candidate', 考生编号: 'TEST-CANDIDATE', 报考专业: '计算机科学与技术', 省份: '浙江', 报考类别: '非定向', 年度: year }, 'candidate');
  add('exam', { 姓名: '李嘉言', 账号: 'candidate', 报考专业: '计算机科学与技术', 省份: '浙江', 报考类别: '非定向', 总分: '392', 政治: '74', 外语: '80', 业务课一: '115', 业务课二: '123', 年度: year }, 'candidate');
  add('interview', { 姓名: '李嘉言', 账号: 'candidate', 报考专业: '计算机科学与技术', 复试时间: year + '-12-25T09:00', 地点: '明理楼 302' }, 'candidate');
  add('certRule', { 规则名称: year + '毕业证书编号', 类别: '毕业证书', 批次: year, 数据来源: '预毕业学生', 编号前缀: 'BY{年}', 流水位数: '5', 起始值: '1', 排序字段: '学号', 次排序字段: '姓名', 顺序: '升序', 核对编号前缀: 'HD' });
  if (commands.length) await post(api, 'records', commands);
}

async function post(api: APIRequestContext, path: string, data: unknown) {
  const response = await api.post(path, { data });
  if (!response.ok()) throw new Error('Fixture preparation failed at ' + path + ': ' + await response.text());
}
