# Bayesian Player-Skill Model & Calibration Guide

## 1. Design Philosophy

Adaptive difficulty should respond to **sustained evidence of player competence**, not noisy single-turn outcomes or naive heuristics such as *"fast clicks = high skill"*. A deliberate, methodical player who reads abilities carefully and selects optimal counters should never be penalized for slower reaction time.

Accordingly, the analytics subsystem enforces a strict three-stage separation:
1. **Raw Telemetry (`PlayerTelemetry`, `EncounterTelemetry`)**: Records objective turn-by-turn events and actionable prompt latencies (strictly excluding menu browsing, exploration, dialogue, and idle gaps outside `[120 ms, 15,000 ms]`).
2. **Feature Extraction (`FeatureExtractor`)**: Compresses correlated raw metrics into 5 low-correlation discrete observations (`LOW`, `MEDIUM`, `HIGH`), returning `Optional.empty()` when data is missing or insufficient.
3. **Bayesian Inference (`BayesianEstimator`)**: Maintains a normalized posterior distribution over latent skill classes $S \in \{\text{Beginner}, \text{Intermediate}, \text{Advanced}\}$.

## 2. Mathematical Formulation

Given prior probabilities $P(S)$ (default: Beginner $0.50$, Intermediate $0.35$, Advanced $0.15$) and an encounter's observed feature set $E = \{e_1, \dots, e_m\}$ (skipping any missing features):

$$
\log P(S \mid E) = \log P(S) + \sum_{j : e_j \text{ observed}} \log P(e_j \mid S) - \log Z
$$

where $\log Z$ is computed via the **log-sum-exp** trick for numerical stability across arbitrarily many encounters. A small posterior floor ($\epsilon = 10^{-6}$) prevents permanent lock-in if a player's competence improves over a long session.

### Laplace Smoothing

Every discrete feature likelihood is smoothed with configurable $\alpha > 0$ (default $\alpha = 1.0$):

$$
P(e_j = k \mid S) = \frac{c_{j,S,k} + \alpha}{\sum_{k'=1}^{K} c_{j,S,k'} + K\alpha}
$$

This guarantees strictly positive likelihoods and prevents zero-count collapse.

### Extracted Features & Anti-Double-Counting

To respect the Naive Bayes conditional independence assumption as closely as possible:
1. `DAMAGE_EFFICIENCY`: Ratio of damage dealt to damage received (+10 smoothing denominator).
2. `RESOURCE_EFFICIENCY`: Weighted composite of remaining HP ratio, remaining MP ratio, and ability effectiveness.
3. `TACTICAL_ADAPTATION`: Counterplay success rate, adaptation after enemy tactic shifts, action diversity, and penalty for repeated ineffective actions.
4. `SURVIVAL_OUTCOME`: Encounter victory/defeat combined with remaining HP band.
5. `DECISION_CONSISTENCY`: Coefficient of variation ($\sigma / \mu$) of valid actionable decision latencies (only emitted when $\ge 3$ valid samples exist). Slow steady players and fast steady players both score `HIGH`.

### Insufficient Evidence Gate

`BayesianEstimator.updateFromFeatures` requires at least **3 present features** (and `FeatureExtractor` requires completed encounters with $\ge 2$ turns) before updating the posterior.

## 3. Confidence-Aware Adaptive Difficulty Control

`DifficultyController` consumes `PlayerSkillModel`:
- **Expected Skill Score**: $E[\text{skill}] = 0.0 \cdot P(\text{Beg}) + 0.5 \cdot P(\text{Int}) + 1.0 \cdot P(\text{Adv}) \in [0, 1]$.
- **Entropy-Based Confidence**: $C = 1 - \frac{H(P)}{\log 3} \in [0, 1]$.
- **Safeguards**:
  - Minimum encounter threshold (`minEncountersBeforeAdaptation = 2`) before leaving baseline difficulty.
  - Confidence damping: $\text{step} = \Delta \cdot (0.25 + 0.75 C)$.
  - Step cap: $|\text{step}| \le 0.08$ per encounter (a single win/loss cannot cause a spike).
  - Hysteresis deadband (`0.04`, widened $1.5\times$ on direction reversal) to prevent rapid oscillation.
  - Hard bounds (`[0.70, 1.45]`) and optional fixed-difficulty modes (`FIXED_EASY`, `FIXED_NORMAL`, `FIXED_HARD`).
- **Multi-Dimensional Scaling (`DifficultyProfile`)**: Adjusts enemy `damageMultiplier`, `defenseMultiplier`, `aggression`, and `decisionQuality`—never merely inflating HP.

## 4. Model Calibration & Future Work

> **Important**: The default pseudo-count tables in `BayesianEstimator.defaultInitialLikelihoodCounts()` are **configurable initial domain priors**, not empirically validated parameters.

### Recommended Calibration Workflow
1. Collect anonymized `EncounterTelemetry` logs across playtesters spanning beginner, intermediate, and experienced RPG players.
2. Estimate empirical bin frequencies $\hat{c}_{j,S,k}$ per skill cohort via maximum likelihood or Dirichlet-Multinomial posterior updates.
3. Cross-validate classification accuracy and Brier score across held-out encounters, tuning $\alpha$ and discretization thresholds.

### Future Statistical Improvements
- **Hierarchical Bayesian Model / Dynamic State-Space Model**: Introduce a Markov transition matrix $P(S_t \mid S_{t-1})$ so player skill naturally drifts as players learn the game.
- **Bayesian Network**: Explicitly model residual dependencies between `RESOURCE_EFFICIENCY` and `SURVIVAL_OUTCOME` instead of assuming full conditional independence.
