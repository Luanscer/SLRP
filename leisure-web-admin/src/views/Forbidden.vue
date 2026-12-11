<template>
  <div style="text-align: center; padding: 80px 20px">
    <el-result icon="warning" title="无权访问" sub-title="当前账号没有该页面的访问权限，请切换门户或联系管理员。">
      <template #extra>
        <el-button type="primary" @click="$router.push('/portal')">回到工作台</el-button>
      </template>
    </el-result>
  </div>
</template>

<script setup></script>
