<template>
  <div class="public-page">
    <header class="public-top">
      <router-link to="/" class="brand" style="padding:0">
        <span class="brand-mark">群</span>
        <span class="brand-text"><span class="brand-name">群码分享</span><span class="brand-sub">GROUP QR SHARE</span></span>
      </router-link>
    </header>
    <main class="public-main">
      <div class="share-status">
        <div class="mark"><SvgIcon name="alert" /></div>
        <h2>找不到这个页面</h2>
        <p>链接可能输入有误，或者页面已经被移动。请检查地址后重试。</p>
        <router-link to="/" class="btn btn-signal btn-lg">返回首页</router-link>
      </div>
    </main>
  </div>
</template>

<script setup>
import SvgIcon from '../components/SvgIcon.vue'
</script>
