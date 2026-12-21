package com.wally.coffee.loupe;

import com.wally.coffee.batch.CoffeeText;
import java.util.List;
import java.util.Locale;

import com.wally.coffee.plant.CoffeePlantBlockEntity;
import com.wally.coffee.drying.DryingRackBlockEntity;
import com.wally.coffee.world.EnvironmentSampler;
import com.wally.coffee.grind.HandGrinderBlockEntity;
import com.wally.coffee.brew.PourOverBrewerBlockEntity;
import com.wally.coffee.roast.RoastingPanBlockEntity;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.drying.DryingBatches;
import com.wally.coffee.sim.drying.DryingConditions;
import com.wally.coffee.sim.drying.DryingSimulator;
import com.wally.coffee.sim.grind.HandGrinder;
import com.wally.coffee.sim.plant.Environment;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.GrowthSimulator;
import com.wally.coffee.sim.plant.PlantState;
import com.wally.coffee.sim.plant.SiteProblem;
import com.wally.coffee.sim.roast.RoastBatches;
import com.wally.coffee.sim.roast.RoastResult;
import com.wally.coffee.sim.roast.RoastState;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;

// Reports everything a coffee plant, drying rack, roasting pan, hand grinder or brewer is tracking
public class CoffeeLoupeItem extends Item {
    public CoffeeLoupeItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof PourOverBrewerBlockEntity brewer) {
            if (context.getPlayer() != null && context.getLevel() instanceof ServerLevel) {
                report(context.getPlayer(), brewer);
            }
            return InteractionResult.SUCCESS;
        }
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof HandGrinderBlockEntity grinder) {
            if (context.getPlayer() != null && context.getLevel() instanceof ServerLevel) {
                report(context.getPlayer(), grinder);
            }
            return InteractionResult.SUCCESS;
        }
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof RoastingPanBlockEntity pan) {
            if (context.getPlayer() != null && context.getLevel() instanceof ServerLevel) {
                report(context.getPlayer(), pan);
            }
            return InteractionResult.SUCCESS;
        }
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof DryingRackBlockEntity rack) {
            Player player = context.getPlayer();
            if (player != null && context.getLevel() instanceof ServerLevel level) {
                report(player, rack, EnvironmentSampler.sampleDrying(level, context.getClickedPos()));
            }
            return InteractionResult.SUCCESS;
        }
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof CoffeePlantBlockEntity entity)) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (player != null && context.getLevel() instanceof ServerLevel level) {
            report(player, entity, EnvironmentSampler.sample(level, context.getClickedPos()),
                    EnvironmentSampler.pollenDonors(level, context.getClickedPos()));
        }
        return InteractionResult.SUCCESS;
    }

    private static void report(Player player, CoffeePlantBlockEntity entity, Environment env, List<Genetics> donors) {
        Genetics genetics = entity.genetics();
        PlantState plant = entity.plant();

        title(player, entity);
        CoffeeText.genetics(genetics).forEach(player::sendSystemMessage);
        player.sendSystemMessage(Component.translatable("coffeebarista.loupe.stage",
                Component.translatable("coffeebarista.stage." + plant.stage.id()),
                percent(plant.progress / plant.stage.duration())));
        player.sendSystemMessage(Component.translatable("coffeebarista.loupe.health", whole(plant.health), whole(plant.stress),
                Component.translatable("coffeebarista.condition." + plant.condition().id())));
        player.sendSystemMessage(Component.translatable("coffeebarista.loupe.supply", whole(plant.hydration), whole(plant.nutrients)));
        player.sendSystemMessage(Component.translatable("coffeebarista.loupe.climate", String.format(Locale.ROOT, "%.2f", env.effectiveTemperature()),
                altitude(env.altitude()), env.light(), Component.translatable("coffeebarista.loupe." + (env.shaded() ? "shade" : "sun"))));
        player.sendSystemMessage(Component.translatable("coffeebarista.loupe.ground",
                Component.translatable("coffeebarista.soil." + env.soil().name().toLowerCase(java.util.Locale.ROOT)),
                Component.translatable("coffeebarista.loupe." + (env.waterNearby() || env.raining() ? "wet" : "dry")),
                percent(GrowthSimulator.fit(genetics, plant, env))));
        if (plant.samples > 0) {
            player.sendSystemMessage(Component.translatable("coffeebarista.loupe.fruit",
                    CoffeeText.grade(FruitGrade.fromScore(plant.averageQuality()))));
        }
        advise(player, genetics, plant, env, donors);
    }

    // What the player can do about whatever is holding the plant back, one line each, so no problem is left unexplained
    private static void advise(Player player, Genetics genetics, PlantState plant, Environment env, List<Genetics> donors) {
        Component species = CoffeeText.species(genetics.species());
        if (plant.diseased) {
            player.sendSystemMessage(Component.translatable("coffeebarista.loupe.advice.diseased").withStyle(ChatFormatting.YELLOW));
        }
        if (GrowthSimulator.waterFit(plant) < 1) {
            player.sendSystemMessage(Component.translatable("coffeebarista.loupe.advice.water").withStyle(ChatFormatting.YELLOW));
        }
        if (GrowthSimulator.nutrientFit(plant) < 1) {
            String advice = plant.stage.harvestable()
                    ? "coffeebarista.loupe.advice.nutrients_ripe" : "coffeebarista.loupe.advice.nutrients";
            player.sendSystemMessage(Component.translatable(advice).withStyle(ChatFormatting.YELLOW));
        }
        if (!genetics.species().selfFertile() && donors.stream().noneMatch(donor -> genetics.species().acceptsPollenFrom(donor.species()))) {
            player.sendSystemMessage(Component.translatable("coffeebarista.loupe.advice.partner", species,
                    EnvironmentSampler.POLLEN_RANGE, EnvironmentSampler.POLLEN_HEIGHT).withStyle(ChatFormatting.YELLOW));
        }
        for (SiteProblem problem : GrowthSimulator.siteProblems(genetics, env)) {
            player.sendSystemMessage((switch (problem) {
                case TOO_HOT -> Component.translatable("coffeebarista.loupe.advice.too_hot");
                case TOO_COLD -> Component.translatable("coffeebarista.loupe.advice.too_cold");
                case TOO_DARK -> Component.translatable("coffeebarista.loupe.advice.too_dark");
                case SCORCHING -> Component.translatable("coffeebarista.loupe.advice.scorch", species);
            }).withStyle(ChatFormatting.YELLOW));
        }
    }

    private static void report(Player player, DryingRackBlockEntity rack, DryingConditions conditions) {
        title(player, rack);
        player.sendSystemMessage(Component.translatable("coffeebarista.drying.air",
                Component.translatable("coffeebarista.loupe." + (conditions.inSun() ? "sun" : "shade")),
                Component.translatable("coffeebarista.drying." + (conditions.wet() ? "rained_on" : "kept_dry"))));
        if (rack.lots().isEmpty()) {
            player.sendSystemMessage(Component.translatable("coffeebarista.drying.empty"));
        }
        for (DryingRackBlockEntity.Lot lot : rack.lots()) {
            CoffeeBatch origin = lot.origin();
            CoffeeBatch now = lot.dried();
            player.sendSystemMessage(Component.translatable("coffeebarista.drying.lot", lot.cherries().getCount(),
                    CoffeeText.species(origin.species()), String.format(Locale.ROOT, "%.1f", now.moisture()),
                    CoffeeText.dryingStatus(lot.status()), CoffeeText.grade(now.grade())));
            if (DryingBatches.mouldy(lot.state())) {
                player.sendSystemMessage(Component.translatable("coffeebarista.drying.mouldy").withStyle(ChatFormatting.RED));
            }
            // Only an estimate: it assumes the present conditions hold
            DryingSimulator.ticksUntilDried(lot.state(), origin.species(), conditions).ifPresent(ticks -> {
                if (ticks > 0) {
                    player.sendSystemMessage(Component.translatable(conditions.inSun() ? "coffeebarista.drying.eta" : "coffeebarista.drying.eta_shade",
                                    (ticks + 1199) / 1200)
                            .withStyle(ChatFormatting.GRAY));
                }
            });
        }
    }

    private static void report(Player player, RoastingPanBlockEntity pan) {
        title(player, pan);
        player.sendSystemMessage(Component.translatable("coffeebarista.roast.heat",
                CoffeeText.roastHeat(RoastingPanBlockEntity.heatBelow(pan.getLevel(), pan.getBlockPos()))));
        if (pan.isEmpty()) {
            player.sendSystemMessage(Component.translatable("coffeebarista.roast.empty"));
            return;
        }
        RoastState roast = pan.roast();
        player.sendSystemMessage(Component.translatable("coffeebarista.roast.beans", pan.beans().getCount(),
                CoffeeText.roastPhase(roast.phase()), whole(roast.beanTemperature), CoffeeText.clock(roast.seconds()),
                String.format(Locale.ROOT, "%.1f", roast.moisture)));
        if (!RoastBatches.started(roast)) {
            player.sendSystemMessage(Component.translatable("coffeebarista.roast.still_green").withStyle(ChatFormatting.GRAY));
            return;
        }
        RoastResult now = pan.preview().orElseThrow();
        Component outcome = CoffeeText.roastOutcome(now.outcome(), now.defect())
                .withStyle(now.defective() ? ChatFormatting.RED : ChatFormatting.GOLD);
        player.sendSystemMessage(Component.translatable("coffeebarista.roast.preview", outcome,
                CoffeeText.grade(FruitGrade.fromScore(Math.floor(now.quality())))).withStyle(ChatFormatting.GRAY));
    }

    // The name of the block being reported on, as a bold green heading above the details
    private static void title(Player player, BlockEntity entity) {
        player.sendSystemMessage(entity.getBlockState().getBlock().getName().withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
    }

    private static Component altitude(int blocks) {
        if (blocks == 0) {
            return Component.translatable("coffeebarista.loupe.sea_level");
        }
        return Component.translatable(blocks > 0 ? "coffeebarista.loupe.above_sea" : "coffeebarista.loupe.below_sea", Math.abs(blocks));
    }

    private static void report(Player player, HandGrinderBlockEntity grinder) {
        title(player, grinder);
        player.sendSystemMessage(Component.translatable("coffeebarista.grind.setting", CoffeeText.grindSize(grinder.setting())));
        if (grinder.isEmpty()) {
            player.sendSystemMessage(Component.translatable("coffeebarista.grind.empty"));
            return;
        }
        CoffeeBatch roasted = HandGrinderBlockEntity.grindable(grinder.beans()).orElseThrow();
        player.sendSystemMessage(Component.translatable("coffeebarista.grind.load", grinder.beans().getCount(),
                CoffeeText.roast(roasted.roast().orElseThrow()), grinder.turns(), grinder.turnsNeeded()));
        player.sendSystemMessage(Component.translatable("coffeebarista.grind.preview",
                CoffeeText.grind(HandGrinder.grind(roasted.roast().orElseThrow(), grinder.setting()))).withStyle(ChatFormatting.GRAY));
    }

    private static void report(Player player, PourOverBrewerBlockEntity brewer) {
        title(player, brewer);
        if (!brewer.hasFilter()) {
            player.sendSystemMessage(Component.translatable("coffeebarista.brew.no_filter"));
            return;
        }
        if (brewer.grounds().isEmpty()) {
            player.sendSystemMessage(Component.translatable("coffeebarista.brew.no_grounds"));
            return;
        }
        int grounds = brewer.grounds().getCount();
        CoffeeBatch ground = PourOverBrewerBlockEntity.brewable(brewer.grounds()).orElseThrow();
        player.sendSystemMessage(Component.translatable("coffeebarista.brew.filter", grounds, whole(grounds * PourOver.DOSE_PER_GROUNDS),
                CoffeeText.grind(ground.grind().orElseThrow()), CoffeeText.roast(ground.roast().orElseThrow())));
        if (brewer.pours() == 0) {
            player.sendSystemMessage(Component.translatable("coffeebarista.brew.add_water"));
            return;
        }
        // Ratio, contact time and extraction as the cups will carry them
        CoffeeBatch preview = PourOver.brew(ground, grounds, brewer.pours());
        player.sendSystemMessage(CoffeeText.brew(preview.brew().orElseThrow()));
        player.sendSystemMessage(CoffeeText.extraction(preview.extraction().orElseThrow()));
        player.sendSystemMessage(brewer.cups() > 0
                ? Component.translatable("coffeebarista.brew.ready", brewer.cups())
                : Component.translatable("coffeebarista.brew.dripping", CoffeeText.clock(brewer.seconds()), CoffeeText.clock(brewer.drawdown()))
                        .withStyle(ChatFormatting.GRAY));
    }

    private static int whole(double value) {
        return (int) Math.round(value);
    }

    private static int percent(double fraction) {
        return (int) Math.round(Math.clamp(fraction, 0, 1) * 100);
    }
}
