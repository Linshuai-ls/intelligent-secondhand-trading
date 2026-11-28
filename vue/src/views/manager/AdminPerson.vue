<template><Person admin @update:user="$emit('update:user')" /></template>
<script>
import Person from '@/views/front/Person'
export default { components: { Person } }
</script>
