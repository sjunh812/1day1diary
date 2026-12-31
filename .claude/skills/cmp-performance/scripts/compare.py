"""Macrobenchmark와 xcresulttool의 회차별 수치를 비교한다."""

import argparse
import json
import math
from pathlib import Path
from statistics import median


def numbers(values):
    if (
        not isinstance(values, list)
        or not values
        or any(type(v) not in (int, float) or not math.isfinite(v) for v in values)
    ):
        raise ValueError("표본이 없거나 숫자가 올바르지 않습니다.")
    return values


def add(rows, key, samples, sampled=False):
    if key in rows:
        raise ValueError("같은 지표가 중복됩니다. 기기와 시험별로 파일을 나눠주세요.")
    if not sampled:
        data = numbers(samples)
        rows[key] = (len(data), {"중앙값": median(data), "최소": min(data), "최대": max(data)})
        return

    # AndroidX MetricResult와 같은 선형 보간
    frames = sorted(numbers([frame for run in samples for frame in numbers(run)]))
    stats = {"프레임 수": len(frames)}
    for p in (50, 95, 99):
        pos = (len(frames) - 1) * p / 100
        lo = math.floor(pos)
        stats[f"P{p}"] = frames[lo] + (pos - lo) * (frames[math.ceil(pos)] - frames[lo])
    if key[-1] == "frameOverrunMs":
        stats["마감 초과율(%, 차이는 %p)"] = 100 * sum(x > 0 for x in frames) / len(frames)
    rows[key] = (len(samples), stats)


def read(path):
    raw = json.loads(path.read_text(encoding="utf-8"))
    rows = {}
    if isinstance(raw, dict) and "benchmarks" in raw:
        context = raw["context"]
        build = context["build"]
        device = ("Android", build["model"], build["fingerprint"], context["compilationMode"])
        for test in raw["benchmarks"]:
            if test.get("thermalThrottleSleepSeconds"):
                raise ValueError("발열로 대기한 회차입니다. 식힌 뒤 다시 측정하세요.")
            case = (test["className"], test["name"], json.dumps(test["params"], sort_keys=True))
            for group in ("metrics", "sampledMetrics"):
                for name, metric in test[group].items():
                    add(rows, case + (name,), metric["runs"], group == "sampledMetrics")
    else:
        devices = set()
        tests = [raw] if isinstance(raw, dict) else raw
        for test in tests:
            for run in test["testRuns"]:
                devices.add(run["device"]["deviceId"])
                config = run["testPlanConfiguration"]["configurationName"]
                for metric in run["metrics"]:
                    key = (
                        test["testIdentifier"],
                        config,
                        metric.get("identifier") or metric["displayName"],
                        metric["unitOfMeasurement"],
                    )
                    add(rows, key, metric["measurements"])
        if len(devices) != 1 or not all(devices):
            raise ValueError("한 대의 실기기 결과만 사용하세요.")
        device = ("iOS", devices.pop())
    if not rows:
        raise ValueError("측정 지표가 없습니다.")
    return device, rows


def compare(paths):
    if len({(p.stat().st_dev, p.stat().st_ino) for p in paths}) != 4:
        raise ValueError("서로 다른 네 회차의 결과 파일이 필요합니다.")
    devices, runs = zip(*(read(p) for p in paths))
    if len(set(devices)) != 1 or any(run.keys() != runs[0].keys() for run in runs):
        raise ValueError("기기, 시험, 단위 또는 지표 구성이 다릅니다.")
    lines = ["시험 / 지표\t반복 수\t통계\tA1\tB1\tA2\tB2\tB1−A1\tB2−A2"]
    for key in sorted(runs[0]):
        counts, values = zip(*(run[key] for run in runs))
        if len(set(counts)) != 1 or any(v.keys() != values[0].keys() for v in values):
            raise ValueError("반복 수 또는 통계 종류가 다릅니다.")
        for stat in values[0]:
            a, b, c, d = (v[stat] for v in values)
            fields = [f"{x:.6g}" for x in (a, b, c, d, b - a, d - c)]
            lines.append("\t".join([" / ".join(key), str(counts[0]), stat, *fields]))
    return "\n".join(lines)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("results", type=Path, nargs=4, metavar="JSON", help="A1 B1 A2 B2 순서")
    try:
        print(compare(parser.parse_args().results))
    except (OSError, KeyError, ValueError, TypeError, AttributeError, OverflowError) as error:
        parser.error(f"비교할 수 없습니다. {error}")
