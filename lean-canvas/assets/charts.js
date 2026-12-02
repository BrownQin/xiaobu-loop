(function() {
  var style = getComputedStyle(document.documentElement);
  var accent = style.getPropertyValue('--accent').trim() || '#3B82C4';
  var accent2 = style.getPropertyValue('--accent2').trim() || '#E8923C';
  var ink = style.getPropertyValue('--ink').trim() || '#1F2937';
  var muted = style.getPropertyValue('--muted').trim() || '#6B7280';
  var rule = style.getPropertyValue('--rule').trim() || '#E5DFD4';
  var bg2 = style.getPropertyValue('--bg2').trim() || '#F2EEE6';

  // --- Radar: 知识点掌握度 ---
  var radar = echarts.init(document.getElementById('chart-radar'), null, { renderer: 'svg' });
  radar.setOption({
    tooltip: { appendToBody: true },
    animation: false,
    legend: {
      data: ['当前掌握度', '两周后预期'],
      bottom: 0,
      textStyle: { color: ink, fontSize: 12 }
    },
    radar: {
      indicator: [
        { name: '拼音', max: 100 },
        { name: '字词', max: 100 },
        { name: '阅读理解', max: 100 },
        { name: '100以内加减', max: 100 },
        { name: '表内乘法', max: 100 },
        { name: '简单应用题', max: 100 },
        { name: '时间单位', max: 100 }
      ],
      center: ['50%', '50%'],
      radius: '65%',
      name: { color: ink, fontSize: 13, fontWeight: 500 },
      splitArea: {
        areaStyle: {
          color: [bg2, 'rgba(255,255,255,0.5)', bg2, 'rgba(255,255,255,0.5)']
        }
      },
      splitLine: { lineStyle: { color: rule } },
      axisLine: { lineStyle: { color: rule } }
    },
    series: [{
      type: 'radar',
      data: [
        {
          value: [82, 75, 58, 78, 45, 52, 68],
          name: '当前掌握度',
          lineStyle: { color: accent, width: 2.5 },
          areaStyle: { color: accent + '55' },
          itemStyle: { color: accent }
        },
        {
          value: [95, 90, 75, 92, 78, 70, 88],
          name: '两周后预期',
          lineStyle: { color: accent2, width: 2.5, type: 'dashed' },
          areaStyle: { color: accent2 + '40' },
          itemStyle: { color: accent2 }
        }
      ]
    }]
  });
  window.addEventListener('resize', function() { radar.resize(); });

})();
