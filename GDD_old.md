# High Level Concept & Design

1. What is the game title that communicates the gampeplay and the style of the game?

> The game title is called RPG Terminal, a turn-based game, in pixels, that happens in the whole terminal. The style takes a style of a dungeon crawler or DRPG game, it is also turn-based that involve a player and an enemy.

1. If this game were tweeted in one or two sentences at most that describe the game and why is it fun, what is it?

> A turn-based dungeon crwawler game inside your own terminal. With features such as parry, adaptive enemy and difficulty, and colorful graphic.

1. Genre(s)?

> Turn-based, DRPG, Dungeon crawler.

1. Target Audience?

> Initially, programmers and people who work in the terminal among all ages, game can be played simply by triggering a specific link via a cURL. Although, an option to install it without having to running it in a terminal also exists.

1. What makes this game stand out? How is it different with any other?

> We are mostly comfortable with the genre turn-based game already, this game is different, the whole game happens in a terminal, where most game will bloat the process with a lot of module. It is simple, blazingly fast, and also game mechanics is intuitive.
> Most games you see expect you to download around ~1 GiB of assets, and potentially a lot of memory overhead as well. This game is not, everything happens in your terminal, cURL the game, and you played the game. Game mechanics is also intuitive.

# Product Design

1. Who is the Player?

> The player is a person that stuck in a looped dungeon, only way for the player to survive is to grind throughout the map.

1. What is the fantasy the game grants the Player?

> A dungeon, medieval kind of style.

1. What emotions expected from the Player while playing this game?

> Stress, Ambition, and Ecstacy, and some adrenalie burst as well. Game are intentionally designed so that player won't let their guard down, and is attentive to each challenge being provided.

1. What keeps the player engaged?

> The intuitive mechanism of how the game works. And also the adaptive challenge being given to the player that becomes harder and harder. Not to mention, the feature that the game will reset the whole progress when failure happens.

1. What is the "look and feel" of the game?

> Game are supposed to give the feeling of readiness, and also the design of medievalness.

1. How does this support player's experience?

> Medievalness tend to give the effect of horror, readiness, and also deconstructivism of reality. Player are expected to have a slight dread and familiarity with the game, especially with the intuitive game mechanics.

1. Describe the game world in player-relevant terms

> It's a turn-based game that takes the style of dungeon, and medieval feature, whose monster originates from old myth we used to familiarize a lot.

1. Monetization?

> Game is FOSS, not for profit.

1. Platform?

> PC or laptop that capable of running terminal

 1. Technology?

> Pure Java

 1. How long to complete the game?

> This is an approximation of the developer's experience. As for the recent update on the game mechanics, the developer realized it took around a hour on adaptive difficulty for the whole map to be finished. It may vary depends on how the game will adapt to the player's skill.

# Detailed & Game Systems Design

1. How do game objects and the player’s actions form loops?

> The game looped the moment the player died. Each actions the player take must be careful. It is quite similar to Minesweeper, one bad choice, and everything resets. This is where the loop happens. Giving the idea that the game is endless.

1. Why is this engaging?

> Mostly because of how enemy adapts to player's skill, strategy, and competence. Enemy learn from their own mistake, to further find a way to make the whole game fail. Initially, you may find the game cake walk, but 10 minutes deeper, and you will realize it is started to getting harder. The game traded reflex pressure for mental leverage, letting player read the board, and also improve their strategy in attacking the enemies. Meaning, applying the same strategy may not work in this game.

1. How does this support the player goals?

> By making the game harder that adapts to the player strategy, it is hoped that player able to tolerate any incoming attack and loss, which in the end motivates the player to do better.

1. What emergent results do you expect/hope to see?

> I am hoping to see anybody, at least one Player, except the developer, to completely tackle the whole game. In theory, it is bitter hard for anybody to complete the whole dungeon, assuming no repeat is given. Because as map goes deeper, so is the algorithm that teach enemy to attack better. The final emergent result I hoped to see, is the ecstacy of all the journey that bas been defeated, the feeling of dropping all weights, against all challenges.

1. How does the player move through the game, literally and figuratively, from tutorial to end?

> As simple as WASD walking. Attack enemy by accepting a duel against them. Player may go to a checkpoint to reset their mana and health. Player also continue to the next map.

1. What are their short-term and long-term goals (explicit or implicit)?

> Short-term goals are acquiring items, exp, coins, and also gacha-ing special pet. Long-term goals is to finish the whole map.

Game Systems
What systems are needed to make this game? Which ones are internal (simulation, etc.) and which does the
player interact with?
Interactivity
How are different kinds of interactivity used? (Action/Feedback, ST Cog, LT Cog, Emotional, Social, Cultural)
What is the player doing moment-by-moment? How does the player move through the world? How does
physics/combat/etc. work? A clear, professional-looking sketch of the primary game UX is helpful.
