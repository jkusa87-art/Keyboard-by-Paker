#!/usr/bin/env python3
"""Ikony klawiatury (24×24, linie) → res/drawable/k_*.xml"""
import os
O = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'android/app/src/main/res/drawable'); os.makedirs(O, exist_ok=True)
S = {
 'shift': 'M12 4 L4.5 12 H8.5 V19 H15.5 V12 H19.5 Z', 'back': 'M9 5.5 H20 A1.5 1.5 0 0 1 21.5 7 V17 A1.5 1.5 0 0 1 20 18.5 H9 L2.5 12 Z M12 9.5 L17 14.5 M17 9.5 L12 14.5',
 'enter': 'M20 5 V13 H5 M9 9 L5 13 L9 17', 'search': 'M10.5 4 A6.5 6.5 0 1 1 10.5 17 A6.5 6.5 0 1 1 10.5 4 M15.2 15.2 L20.5 20.5', 'send': 'M3.5 4.5 L21 12 L3.5 19.5 L6 12 Z M6 12 H13', 'next': 'M4 12 H19 M13 6 L19 12 L13 18', 'done': 'M4.5 12.5 L10 18 L20 6.5',
 'emoji': 'M12 3 A9 9 0 1 1 12 21 A9 9 0 1 1 12 3 M8 14 A4.6 4.6 0 0 0 16 14 M9 9 V9.6 M15 9 V9.6', 'globe': 'M12 3 A9 9 0 1 1 12 21 A9 9 0 1 1 12 3 M3 12 H21 M12 3 C15.5 6.5 15.5 17.5 12 21 C8.5 17.5 8.5 6.5 12 3',
 'mic': 'M12 3 A3 3 0 0 1 15 6 V11 A3 3 0 0 1 9 11 V6 A3 3 0 0 1 12 3 M5.5 11 A6.5 6.5 0 0 0 18.5 11 M12 17.5 V21 M8.5 21 H15.5', 'clip': 'M9 4.5 H6.5 A1.5 1.5 0 0 0 5 6 V19.5 A1.5 1.5 0 0 0 6.5 21 H17.5 A1.5 1.5 0 0 0 19 19.5 V6 A1.5 1.5 0 0 0 17.5 4.5 H15 M9 3 H15 V6.5 H9 Z M8.5 11 H15.5 M8.5 15 H13.5',
 'gear': 'M12 8.7 A3.3 3.3 0 1 1 12 15.3 A3.3 3.3 0 1 1 12 8.7 M12 2.8 V5.6 M12 18.4 V21.2 M2.8 12 H5.6 M18.4 12 H21.2 M5.5 5.5 L7.5 7.5 M16.5 16.5 L18.5 18.5 M5.5 18.5 L7.5 16.5 M16.5 7.5 L18.5 5.5',
 'hand': 'M3 6 H21 V18 H3 Z M14.5 6 V18 M17 10 L19 12 L17 14', 'short': 'M13 3 L5 13.5 H11 L10 21 L19 10 H12.5 Z', 'more': 'M9 5 L16 12 L9 19', 'less': 'M15 5 L8 12 L15 19', 'close': 'M5.5 5.5 L18.5 18.5 M18.5 5.5 L5.5 18.5', 'pin': 'M9 3.5 H15 L14.5 10 L18 13.5 H6 L9.5 10 Z M12 13.5 V20.5',
 'trash': 'M4 6.5 H20 M9 6.5 V4 H15 V6.5 M6.5 6.5 L7.5 20.5 H16.5 L17.5 6.5 M10 10.5 V16.5 M14 10.5 V16.5', 'warn': 'M12 3.5 L22 20.5 H2 Z M12 10 V14.5 M12 17.3 V17.6', 'keys': 'M2.5 6 H21.5 V18 H2.5 Z M6 9.5 H6.4 M9.8 9.5 H10.2 M13.8 9.5 H14.2 M17.6 9.5 H18 M8 14.5 H16', 'stop': 'M6.5 6.5 H17.5 V17.5 H6.5 Z',
}
def f(n, d, fill=False): open(f'{O}/k_{n}.xml', 'w').write(f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24"><path android:pathData="{d}" android:strokeColor="#FFFFFFFF" android:strokeWidth="1.9" android:strokeLineCap="round" android:strokeLineJoin="round"{" android:fillColor=" + chr(34) + "#FFFFFFFF" + chr(34) if fill else ""}/></vector>\n')
for n, d in S.items(): f(n, d)
f('shift_on', S['shift'], True); f('caps', S['shift'] + ' M8.5 22 H15.5', True); f('stop', S['stop'], True)
