import os
from shutil import copytree
import sys
from urllib.request import urlopen, urlretrieve
import json
from pathlib import Path

def count_lines(filename):
  """Counts the number of lines in translation."""
  if not os.path.exists(filename):
    return 0
  with open(filename, 'r') as f:
    return sum(1 for line in f)

def copy_directory(src, dst, line_threshold):
  """Copies a directory if the strings.xml file has enough lines."""
  xml_file = os.path.join(src, "strings.xml")
  line_count = count_lines(xml_file)
  if line_count >= line_threshold:
    copytree(src, dst, dirs_exist_ok=True)
    print(f"Copied directory {src} to {dst} (lines: {line_count})")

# Get source by an argument
if len(sys.argv) < 2:
  print("Usage: python get-l10n.py <source_directory>")
  sys.exit(1)
source_dir = sys.argv[1]

line_threshold = 150  # Change this to your desired minimum

# cd to repo root
os.chdir(os.path.dirname(sys.argv[0]))
if (os.path.basename(os.getcwd()) == "scripts"):
  os.chdir("..")

component = "tor-vpn"
translations_url = f"https://hosted.weblate.org/api/components/tor/{component}/translations/"
print("Downloading translation report...")

results = {}

while translations_url != None:
  print("  downloading {}...".format(translations_url))
  with urlopen(translations_url) as response:
    translations = json.load(response)
    for t in translations["results"]:
      results[t['language_code']] = t
    translations_url = translations['next']

for t in translations["results"]:
  results[t['language_code']] = t

# Loop through subdirectories
for root, _, files in os.walk(source_dir):
  for filename in files:
    if filename == "strings.xml":
      # Construct destination directory with same name as source
      lang = os.path.basename(root)[7:]
      dst_dir = os.path.join("app/src/main/res/", os.path.basename(root))
      exists = Path(dst_dir).exists()
      if (lang not in results) and not exists :
        print("skipping {} as it's not in the report".format(lang))
        break # Only need to check one strings.xml per directory
      t = None
      if lang in results:
        t = results[lang]
        print("Checking language {}... percent complete: {} and failing checks: {}".format(lang,  t['translated_percent'], t['failing_checks']))
      else:
        print("Checking language {}...".format(lang))
      if not exists and (t["language_code"] == "en" or t["translated_percent"] != 100 or t["failing_checks"] != 0):
        print("  skipping")
        break # Only need to check one strings.xml per directory
      print("  copying into repo...")
      copy_directory(root, dst_dir, line_threshold)
      break  # Only need to check one strings.xml per directory

