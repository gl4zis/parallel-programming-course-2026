"""Из lab3 запустить python3 report/data/plot_stage2.py. Нужен matplotlib."""
import csv
from pathlib import Path

import matplotlib as mpl
mpl.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.lines import Line2D

root = Path(__file__).parent
styles = {
    "100": ("100 потоков", "#2358ad", "o"),
    "200": ("200 потоков", "#b94c14", "s"),
    "": ("CompletableFuture", "#00776a", "^"),
}
with (root / "stage2_sweep.csv").open() as source:
    data = list(csv.DictReader(source))
ink = "#172c43"
plt.rcParams.update({"font.size": 11, "text.color": ink, "axes.labelcolor": ink,
                     "xtick.color": ink, "ytick.color": ink, "axes.edgecolor": "#a8b7c8",
                     "axes.spines.right": False, "axes.spines.top": False})


def draw(ax, metric, margin, pools, title, ylabel, threshold):
    ax.set_title(f"{title} · запас {margin} мс", loc="left", fontweight="bold", pad=34)
    ax.set_xlabel("Поисков в секунду")
    ax.set_ylabel(ylabel)
    ax.set_axisbelow(True)
    ax.grid(axis="y", color="#dce4ec", linewidth=0.8)
    ax.margins(x=0.06, y=0.13)
    if threshold:
        ax.axhline(threshold, color="#586578", linestyle="--", linewidth=1.3)
    else:
        ax.set_ylim(0, 105)
    if pools == [""]:
        ax.set_xticks([25, 100, 200, 300, 325, 350, 400])
        ax.tick_params(axis="x", labelsize=10)
    else:
        ax.set_xticks([25, 30, 35, 40, 50, 60, 65, 70, 75, 80])

    for pool in pools:
        label, color, marker = styles[pool]
        rows = [r for r in data if r["pool"] == pool and r["margin_ms"] == margin]
        x = [int(r["rate"]) for r in rows]
        y = [float(r[metric]) for r in rows]
        ax.plot(x, y, color=color, lw=2, label=label)
        for i, row in enumerate(rows):
            if row["verdict"] == "HOLDS":
                ax.scatter(x[i], y[i], marker=marker, s=48, color=color, edgecolor="white", zorder=3)
            else:
                ax.scatter(x[i], y[i], marker="x", s=65, linewidths=2, color=color, zorder=3)
    handles, labels = ax.get_legend_handles_labels()
    handles.append(Line2D([], [], color=ink, marker="x", linestyle="none", markersize=8, mew=2))
    labels.append("fails")
    ax.legend(handles, labels, frameon=False, loc="lower left", bbox_to_anchor=(0, 1.005),
              ncol=3, borderaxespad=0, columnspacing=1.3, handlelength=1.5, fontsize=10)


for name, metric, label, limit in [
    ("p99", "p99ms", "p99, мс", 300),
    ("answered", "answered_pct", "Ключи с ответом OK, %", 98),
]:
    fig, axes = plt.subplots(2, 2, figsize=(12, 8.2), sharey="col", layout="constrained")
    for row, margin in zip(axes, ["10", "20"]):
        draw(row[0], metric, margin, ["100", "200"], "Блокирующая", label, limit)
        draw(row[1], metric, margin, [""], "Асинхронная", label, limit)
    fig.savefig(root / f"stage2_{name}.png", dpi=155)
    plt.close(fig)

fig, axes = plt.subplots(1, 2, figsize=(12, 4.3), layout="constrained")
for axis, margin in zip(axes, ["10", "20"]):
    draw(axis, "partial_pct", margin, ["100", "200"], "Блокирующая", "Неполные поиски, %", None)
fig.savefig(root / "stage2_pool.png", dpi=155)
