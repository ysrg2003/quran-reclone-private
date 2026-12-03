"""Bottom edge of the Tarteelak icon label in the last uiautomator dump."""
import re
import xml.etree.ElementTree as ET

try:
    root = ET.parse('/tmp/ui.xml').getroot()
except Exception:
    print('')
    raise SystemExit

for node in root.iter('node'):
    text = (node.get('text') or '') + (node.get('content-desc') or '')
    if 'ترتيلك' in text:
        nums = re.findall(r'-?\d+', node.get('bounds') or '')
        if len(nums) == 4:
            print(nums[3])
            raise SystemExit
print('')
