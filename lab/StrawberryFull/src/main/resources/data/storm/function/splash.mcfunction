schedule function storm:splash 5t replace
execute at @a align xyz positioned ~0.5 ~0.5 ~0.5 run function storm:scan
execute if predicate storm:thunder at @a run function storm:waves
execute if predicate storm:thunder at @e[type=#minecraft:boat] if block ~ ~-0.3 ~ minecraft:water run function storm:spray
