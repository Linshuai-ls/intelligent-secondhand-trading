// 仅显示当前类别有意义的字段；后台仍校验全部字段。
export function relevantFields(fields, category) {
  const electronic = ['电脑与配件', '手机与平板', '数码影音', '家用电器'].includes(category)
  const computer = ['电脑与配件', '手机与平板'].includes(category)
  return Object.fromEntries(
    Object.entries(fields).filter(
      ([key]) =>
        (!category || key !== 'repairHistory' || electronic) &&
        (!category || !['memoryGb', 'storageGb'].includes(key) || computer)
    )
  )
}
