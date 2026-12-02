(function() {
  var style = getComputedStyle(document.documentElement);
  var accent = style.getPropertyValue('--accent').trim() || '#3B82C4';
  var accent2 = style.getPropertyValue('--accent2').trim() || '#E8923C';
  var ink = style.getPropertyValue('--ink').trim() || '#1F2937';
  var muted = style.getPropertyValue('--muted').trim() || '#6B7280';
  var rule = style.getPropertyValue('--rule').trim() || '#E5DFD4';
  var bg2 = style.getPropertyValue('--bg2').trim() || '#F2EEE6';

  // --- Radar: ?????? ---
  var radar = echarts.init(document.getElementById('chart-radar'), null, { renderer: 'svg' });
  radar.setOption({
    tooltip: { appendToBody: true },
    animation: false,
    legend: {
      data: ['?????', '?????'],
      bottom: 0,
      textStyle: { color: ink, fontSize: 12 }
    },
    radar: {
      indicator: [
        { name: '??', max: 100 },
        { name: '??', max: 100 },
        { name: '????', max: 100 },
        { name: '100????', max: 100 },
        { name: '????', max: 100 },
        { name: '?????', max: 100 },
        { name: '????', max: 100 }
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
          name: '?????',
          lineStyle: { color: accent, width: 2.5 },
          areaStyle: { color: accent + '55' },
          itemStyle: { color: accent }
        },
        {
          value: [95, 90, 75, 92, 78, 70, 88],
          name: '?????',
          lineStyle: { color: accent2, width: 2.5, type: 'dashed' },
          areaStyle: { color: accent2 + '40' },
          itemStyle: { color: accent2 }
        }
      ]
    }]
  });
  window.addEventListener('resize', function() { radar.resize(); });

})();
