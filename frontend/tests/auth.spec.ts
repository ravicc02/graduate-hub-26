import { test, expect, request, type APIRequestContext } from '@playwright/test';
import { randomUUID } from 'node:crypto';

const base = () => (process.env.TEST_BASE_URL || 'http://127.0.0.1:8262') + '/api/';
const headers = { 'X-Yanzhou': '1' };

async function issue(login: string, password: string) {
  const client = await request.newContext({ baseURL: base(), extraHTTPHeaders: headers });
  try {
    const response = await client.post('oauth2/token', { data: { login, password } });
    expect(response.ok()).toBeTruthy();
    return (await response.json()).accessToken as string;
  } finally {
    await client.dispose();
  }
}
async function bearer(token: string) {
  return request.newContext({ baseURL: base(), extraHTTPHeaders: { ...headers, Authorization: 'Bearer ' + token } });
}
async function createUser(admin: APIRequestContext, name: string, password: string) {
  const response = await admin.post('users', { data: [{ login: name, name: '认证回归用户', role: 'S', department: '', password }] });
  expect(response.ok()).toBeTruthy();
}

test('退出只撤销当前 JWT，重复退出成功，其他设备仍可访问', async () => {
  const password = process.env.TEST_ACCOUNT_PASSWORD!;
  const admin = await bearer(await issue('admin', password));
  const login = 'auth_logout_' + randomUUID();
  await createUser(admin, login, password);
  const first = await bearer(await issue(login, password));
  const second = await bearer(await issue(login, password));
  try {
    expect((await first.get('workspace')).status()).toBe(200);
    expect((await first.post('logout', { data: {} })).status()).toBe(200);
    expect((await first.get('workspace')).status()).toBe(401);
    expect((await first.post('logout', { data: {} })).status()).toBe(200);
    expect((await second.get('workspace')).status()).toBe(200);
  } finally {
    await Promise.all([admin.dispose(), first.dispose(), second.dispose()]);
  }
});

test('改密撤销全部 JWT 和 Session，停用再启用不会恢复旧 JWT', async () => {
  const password = process.env.TEST_ACCOUNT_PASSWORD!;
  const admin = await bearer(await issue('admin', password));
  const login = 'auth_password_' + randomUUID();
  const nextPassword = randomUUID();
  await createUser(admin, login, password);
  const first = await bearer(await issue(login, password));
  const second = await bearer(await issue(login, password));
  const session = await request.newContext({ baseURL: base(), extraHTTPHeaders: headers });
  let fresh: APIRequestContext | undefined;
  try {
    expect((await session.post('login', { data: { login, password } })).status()).toBe(200);
    expect((await session.get('workspace')).status()).toBe(200);
    expect((await first.post('password', { data: { old: password, password: nextPassword } })).status()).toBe(200);
    expect((await first.get('workspace')).status()).toBe(401);
    expect((await second.get('workspace')).status()).toBe(401);
    expect((await session.get('workspace')).status()).toBe(401);
    fresh = await bearer(await issue(login, nextPassword));
    expect((await fresh.get('workspace')).status()).toBe(200);
    expect((await admin.post('users', { data: [{ login, active: false }] })).status()).toBe(200);
    expect((await fresh.get('workspace')).status()).toBe(401);
    expect((await admin.post('users', { data: [{ login, active: true }] })).status()).toBe(200);
    expect((await fresh.get('workspace')).status()).toBe(401);
    const renewed = await bearer(await issue(login, nextPassword));
    expect((await renewed.get('workspace')).status()).toBe(200);
    await renewed.dispose();
  } finally {
    await Promise.all([admin.dispose(), first.dispose(), second.dispose(), session.dispose(), fresh?.dispose()]);
  }
});

test('浏览器退出删除 token，服务端拒绝旧 token，改密后可立即重新登录', async ({ page }) => {
  const password = process.env.TEST_ACCOUNT_PASSWORD!;
  const login = 'auth_browser_' + randomUUID();
  const nextPassword = randomUUID();
  const admin = await bearer(await issue('admin', password));
  await createUser(admin, login, password);
  async function signIn(secret: string) {
    await page.goto('/');
    await page.getByPlaceholder('请输入账号').fill(login);
    await page.getByPlaceholder('请输入密码').fill(secret);
    await page.locator('form .primary').click();
    await expect(page.locator('.hero')).toBeVisible();
  }
  try {
    await signIn(password);
    const oldToken = await page.evaluate(() => localStorage.getItem('accessToken'));
    const oldClient = await bearer(oldToken!);
    await page.locator('.profile').click();
    await page.getByRole('button', { name: '退出登录' }).click();
    await expect(page.getByPlaceholder('请输入账号')).toBeVisible();
    expect(await page.evaluate(() => localStorage.getItem('accessToken'))).toBeNull();
    expect((await oldClient.get('workspace')).status()).toBe(401);
    await oldClient.dispose();
    await signIn(password);
    await page.locator('.profile').click();
    await page.getByRole('button', { name: '修改密码' }).click();
    await page.getByLabel('原密码', { exact: true }).fill(password);
    await page.getByLabel('新密码', { exact: true }).fill(nextPassword);
    await page.getByRole('button', { name: '确认修改' }).click();
    await expect(page.getByPlaceholder('请输入账号')).toBeVisible();
    expect(await page.evaluate(() => localStorage.getItem('accessToken'))).toBeNull();
    await signIn(nextPassword);
  } finally {
    await admin.dispose();
  }
});
