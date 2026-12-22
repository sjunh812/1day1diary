"""배지 안내의 한국어 문장과 각 언어의 수량별 자리표시자 검사."""

from pathlib import Path
import unittest
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[2] / "shared/feature"
LANGUAGES = ("values", "values-ko", "values-ja", "values-zh", "values-b+zh+Hans",
             "values-de", "values-es", "values-fr", "values-pt")


def resources(feature, language):
    file = ROOT / feature / "src/commonMain/composeResources" / language / "strings.xml"
    return {item.get("name"): item for item in ET.parse(file).getroot()}


class BadgeCopyTest(unittest.TestCase):
    def test_home_sentences(self):
        home = resources("home", "values-ko")
        for kind, goals, title, action in [
            ("photos", [10], "사진 일기를 {}편 썼어요", "편 더 쓰면 배지를 받아요"),
            ("favorites", [10], "즐겨찾기에 {}편을 담았어요", "편 더 담으면 배지를 받아요"),
            ("places", [10], "서로 다른 {}곳을 기록했어요", "곳 더 기록하면 배지를 받아요"),
            ("entries", [10, 50, 100, 500, 1000], "일기를 {}편 썼어요", "편 더 쓰면 {:,}편 배지를 받아요"),
        ]:
            key = "home_badge_" + kind
            for goal in goals:
                for left, suffix, word in [(1, "_one", "한"), (2, "_two", "두")]:
                    with self.subTest(kind=kind, goal=goal, left=left):
                        actual = home[key].text.replace("%1$s", str(goal - left))
                        body = home[key + suffix].text.replace("%1$s", f"{goal:,}")
                        self.assertEqual(actual, title.format(goal - left))
                        self.assertEqual(body, word + " " + action.format(goal))

    def test_card_and_sheet(self):
        badge = resources("badge", "values-ko")
        self.assertEqual(badge["badges_nearby_title"].text, "곧 받을 수 있는 배지")
        for kind, counts, expected in [
            ("count", [1, 2, 3, 4, 5, 10, 100], "곧 받을 수 있는 배지가 {}개 있어요"),
            ("entries", [1, 2], "{}편 남음"),
            ("places", [1, 2], "{}곳 남음"),
        ]:
            template = badge["badges_nearby_" + kind].find("item[@quantity='other']").text
            for count in counts:
                self.assertEqual(template.replace("%1$d", str(count)), expected.format(count))

    def test_localized_placeholders_and_plural_forms(self):
        for language in LANGUAGES:
            with self.subTest(language=language):
                home = resources("home", language)
                badge = resources("badge", language)
                for kind in ("photos", "favorites", "places", "entries"):
                    key = "home_badge_" + kind
                    self.assertEqual(home[key].text.count("%1$s"), 1)
                    one, two = (home[key + suffix].text for suffix in ("_one", "_two"))
                    self.assertNotEqual(one, two)
                    for line in (one, two):
                        self.assertEqual(line.count("%1$s"), int(kind == "entries"))
                for kind in ("count", "entries", "places"):
                    forms = {item.get("quantity"): item.text for item in badge["badges_nearby_" + kind]}
                    self.assertIn("other", forms)
                    if language in ("values", "values-de", "values-fr", "values-es", "values-pt"):
                        self.assertIn("one", forms)
                    for text in forms.values():
                        self.assertEqual(text.count("%1$d"), 1)


if __name__ == "__main__":
    unittest.main()
