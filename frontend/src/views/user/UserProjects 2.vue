<template>
  <section class="page">
    <div class="page-header">
      <div>
        <h1 class="page-title">我的项目</h1>
        <p class="page-subtitle">查看本人提交的项目和抽取结果通知书。</p>
      </div>
      <el-button type="primary" @click="load">刷新</el-button>
    </div>
    <div class="workspace">
      <el-table :data="items" stripe>
        <el-table-column prop="name" label="项目名称" min-width="180" />
        <el-table-column prop="secret_level" label="涉密要求" width="170" />
        <el-table-column prop="budget_wan" label="预算（万元）" width="120" />
        <el-table-column label="抽取结果" min-width="180">
          <template #default="{ row }">
            <span v-if="row.latest_record?.winner_supplier_name">{{ row.latest_record.winner_supplier_name }}（第{{ row.latest_record.winner_rank }}名）</span>
            <el-tag v-else type="warning">无符合条件供应商</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="created_at" label="提交时间" width="190" />
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button text type="primary" @click="show(row)">通知书</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <el-dialog v-model="visible" title="供应商抽取结果通知书" width="640px">
      <div class="result-notice">{{ selected?.result_notice }}</div>
    </el-dialog>
  </section>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../../api/client'

const items = ref([])
const selected = ref(null)
const visible = ref(false)

async function load() {
  items.value = await api('/projects/mine')
}

function show(row) {
  selected.value = row
  visible.value = true
}

onMounted(load)
</script>
