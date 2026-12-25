<template>
  <div class="page-body">
    <section class="hero">
      <span class="hero-ghost" aria-hidden="true">GROUPS</span>
      <h1><span class="br">[</span>群组管理<span class="br">]</span></h1>
    </section>
    <div class="reg-strip" aria-hidden="true"><i class="m"></i><i class="c"></i><i class="y"></i><i class="line"></i></div>
    <div class="toolbar">
      <div class="toolbar-left"><span class="pg-info" v-if="loading">正在加载群组列表…</span><span class="pg-info" v-else>共 <b>{{ groupStore.groups.length }}</b> 个群组，当前使用 <b>{{ groupStore.currentGroup?.name || '未选择' }}</b></span></div>
      <div class="toolbar-right"><button class="new-btn" type="button" @click="openCreate"><SvgIcon name="plus" />创建群组</button></div>
    </div>
    <div v-if="loading" class="groups-grid" aria-label="正在加载群组" aria-busy="true">
      <div v-for="n in 3" :key="n" class="group-card skeleton-tile sk-group" aria-hidden="true">
        <div class="sk-row between"><span class="sk-line sk-w-45 tall"></span><span class="sk-line sk-w-18"></span></div>
        <span class="sk-line sk-w-90"></span>
        <span class="sk-line sk-w-70"></span>
        <div class="sk-code"><span class="sk-line sk-w-25"></span><span class="sk-line sk-w-35 tall"></span></div>
        <div class="sk-row between"><span class="sk-line sk-w-20"></span><span class="sk-line sk-w-22"></span><span class="sk-line sk-w-25"></span></div>
        <div class="sk-row"><span class="sk-btn"></span><span class="sk-btn ghost"></span><span class="sk-btn short"></span></div>
      </div>
    </div>
    <div v-else-if="!groupStore.groups.length" class="empty-state">
      <div class="empty-mark"><SvgIcon name="users" /></div>
      <h3>还没有群组</h3>
      <p>创建一个群组，把团队里需要分享的链接、文本、图片和邀请二维码放在一起管理。</p>
      <button class="btn btn-signal" type="button" @click="openCreate"><SvgIcon name="plus" />创建第一个群组</button>
    </div>
    <div v-else class="groups-grid">
      <article v-for="g in groupStore.groups" :key="g.id" class="group-card" :class="{ current: g.id === groupStore.currentGroupId }">
        <div class="gc-top">
          <h2 class="gc-name">{{ g.name }}</h2>
          <span class="gc-role" :class="{ owner: g.role === 'OWNER' }">{{ g.role === 'OWNER' ? '群主' : '成员' }}</span>
        </div>
        <p class="gc-desc">{{ g.description || '这个群组还没有填写简介。' }}</p>
        <div class="gc-code">
          <span>邀请码</span>
          <b>{{ g.inviteCode }}</b>
          <button type="button" title="复制邀请码" @click="copyCode(g)"><SvgIcon name="copy" />复制</button>
        </div>
        <div class="gc-stats">
          <span><b>{{ g.memberCount }}</b>位成员</span>
          <span><b>{{ g.qrCount }}</b>个二维码</span>
          <span>群主 <b style="font-family:var(--f-sans);font-size:12px;letter-spacing:0">{{ g.ownerName || '—' }}</b></span>
        </div>
        <div class="gc-actions">
          <button v-if="g.id === groupStore.currentGroupId" class="btn btn-ghost btn-sm" type="button" disabled><SvgIcon name="check" />当前群组</button>
          <button v-else class="btn btn-signal btn-sm" type="button" @click="switchGroup(g)">设为当前群组</button>
          <button class="btn btn-ghost btn-sm" type="button" @click="openQr(g)">二维码</button>
          <button class="btn btn-ghost btn-sm" type="button" @click="openMembers(g)">成员</button>
          <button v-if="g.role === 'OWNER'" class="btn btn-ghost btn-sm" type="button" title="编辑群组" aria-label="编辑群组" @click="openEdit(g)"><SvgIcon name="edit" /></button>
          <button v-if="g.role === 'OWNER'" class="btn btn-ghost btn-sm btn-danger" type="button" title="删除群组" :disabled="deletingId === g.id" @click="removeGroup(g)"><SvgIcon :name="deletingId === g.id ? 'refresh' : 'trash'" :class="{ spin: deletingId === g.id }" />删除</button>
        </div>
      </article>
    </div>

    <el-dialog v-model="dialogOpen" :title="editing ? '编辑群组' : '创建群组'" width="520px" class="app-dialog" append-to-body :close-on-click-modal="false" @closed="formError = ''">
      <form class="dialog-form" @submit.prevent="submitGroup">
        <div v-if="formError" class="form-error" role="alert">{{ formError }}</div>
        <div class="form-field">
          <label for="group-name">群组名称 <small>{{ form.name.length }} / 40</small></label>
          <input id="group-name" v-model="form.name" class="input" maxlength="40" placeholder="例如：源点设计组、2026 春季招新群" />
        </div>
        <div class="form-field">
          <label for="group-desc">群组简介 <small>{{ form.description.length }} / 200</small></label>
          <textarea id="group-desc" v-model="form.description" class="input" rows="4" maxlength="200" placeholder="简单介绍一下这个群组，方便成员了解（选填）"></textarea>
        </div>
        <div class="form-hint">创建群组后，系统会自动生成一个群组邀请二维码，并把您设为群主。</div>
      </form>
      <template #footer>
        <div class="dialog-footer">
          <button class="btn btn-ghost" type="button" @click="dialogOpen = false">取消</button>
          <button class="btn btn-signal" type="button" :disabled="saving" @click="submitGroup"><SvgIcon v-if="saving" name="refresh" class="spin" />{{ saving ? '正在保存…' : (editing ? '保存修改' : '创建群组') }}</button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import SvgIcon from '../components/SvgIcon.vue'
import { groupApi } from '../api'
import { useGroupStore } from '../stores/group'
import { copyText } from '../utils/format'

const route = useRoute()
const router = useRouter()
const groupStore = useGroupStore()
const loading = ref(true)
const dialogOpen = ref(false)
const editing = ref(null)
const saving = ref(false)
const deletingId = ref(null)
const formError = ref('')
const form = reactive({ name: '', description: '' })

async function load() {
  loading.value = true
  try { await groupStore.refresh() }
  catch (e) { if (e.status !== 401) ElMessage.error(e.message || '群组加载失败') }
  finally { loading.value = false }
}

function openCreate() { editing.value = null; form.name = ''; form.description = ''; formError.value = ''; dialogOpen.value = true }
function openEdit(g) { editing.value = g; form.name = g.name; form.description = g.description || ''; formError.value = ''; dialogOpen.value = true }

async function submitGroup() {
  formError.value = ''
  const name = form.name.trim()
  const description = form.description.trim()
  if (name.length < 2 || name.length > 40) { formError.value = '群组名称需为 2–40 个字符'; return }
  if (description.length > 200) { formError.value = '群组简介最多 200 个字符'; return }
  saving.value = true
  try {
    if (editing.value) {
      await groupApi.update(editing.value.id, { name, description })
      await groupStore.refresh()
      ElMessage.success('群组信息已更新')
    } else {
      const g = await groupStore.createGroup({ name, description })
      ElMessage.success(`群组「${g.name}」已创建，邀请二维码已自动生成`)
    }
    dialogOpen.value = false
  } catch (e) { formError.value = e.message || '保存失败，请稍后再试' }
  finally { saving.value = false }
}

async function copyCode(g) {
  const ok = await copyText(g.inviteCode)
  if (ok) ElMessage.success(`邀请码 ${g.inviteCode} 已复制`); else ElMessage.error('复制失败，请手动选择复制')
}
async function removeGroup(g) {
  try {
    await ElMessageBox.confirm(`删除群组「${g.name}」后，该群组下的全部二维码、扫码记录、成员关系和已上传的图片资源都会被一并删除，且无法恢复。确定继续吗？`, '删除群组', { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' })
  } catch (e) { return }
  deletingId.value = g.id
  try {
    await groupApi.remove(g.id)
    await groupStore.refresh()
    ElMessage.success(`群组「${g.name}」已删除`)
  } catch (e) { ElMessage.error(e.message || '删除群组失败，请稍后再试') }
  finally { deletingId.value = null }
}
function switchGroup(g) { groupStore.setCurrentGroup(g.id); ElMessage.success(`已切换到「${g.name}」`) }
function openQr(g) { groupStore.setCurrentGroup(g.id); router.push('/qrcodes') }
function openMembers(g) { groupStore.setCurrentGroup(g.id); router.push('/members') }

onMounted(async () => {
  await load()
  if (route.query.create === '1') {
    openCreate()
    router.replace({ name: 'groups' })
  }
})
</script>