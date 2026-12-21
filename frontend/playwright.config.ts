import {fileURLToPath} from 'node:url'
import {defineConfig} from '@playwright/test'
const smoke=process.env.TEST_BASE_URL?.includes(':8263')||false
export default defineConfig({testDir:'tests',globalSetup:'./tests/global-setup.ts',timeout:180000,workers:1,reporter:'list',use:{baseURL:process.env.TEST_BASE_URL||'http://127.0.0.1:8262',channel:process.env.BROWSER_CHANNEL||'chrome',actionTimeout:4500,screenshot:'only-on-failure'}})
