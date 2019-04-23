/*
 * @author ucchy
 *
 * @license LGPLv3
 *
 * @copyright Copyright ucchy 2013
 */
package com.github.ucchyocean;

import java.io.File;
import java.util.ArrayList;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import lombok.NonNull;
import lombok.val;

import com.google.common.primitives.Ints;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ComplexEntityPart;
import org.bukkit.entity.ComplexLivingEntity;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerFishEvent.State;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BlockIterator;

/**
 * ワイヤロッドプラグイン
 *
 * @author ucchy
 */
public class WireRod extends JavaPlugin implements Listener {

    /**
     * Logger of this plugin
     */
    private final Logger log = LoggerFactory.getLogger("WireRod");

    /**
     * Instance of this plugin
     */
    private static WireRod instance;

    /**
     * Wirerod's name as the metadata
     */
    private static final String NAME = "wirerod";

    /**
     * Wirerod's name as the display (Name in the game)
     */
    private static final String DISPLAY_NAME = "wirerod";

    /**
     *  metadata for preventing falling damage
     */
    private static final String PROTECT_FALL_META_NAME = "wirerodfallprotect";

    private ItemStack item;
    private WireRodConfig config;
    private Optional<ShapedRecipe> recipe;

    static final int MAX_LEVEL = 20;

    public void onEnable() {
        log.info("Starting...");

        instance = this;
        config   = new WireRodConfig(this);

        getServer().getPluginManager().registerEvents(this, this);

        item = new ItemStack(Material.FISHING_ROD, 1);
        val meta = item.getItemMeta();

        meta.setDisplayName(DISPLAY_NAME);

        item.setItemMeta(meta);

        if (config.isEnableCraft()) {
            makeRecipe();
            log.info("Created recipe.");
        }

        log.info("Enabled.");
    }

    @Override
    public void onDisable() {
        // removeRecipe() がない場合、プラグインを再読込した場合に
        // レシピの名前空間名が衝突して IllegalStateException が発生する可能性がある
        removeRecipe();

        log.info("Disabled.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length <= 0) {
            return false;
        }

        // wr IDENTIFIER
        val identifier = args[0];

        // wr reload
        if (identifier.equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("wirerod.reload")) {
                sender.sendMessage(ChatColor.RED + "You don't have permission \"wirerod.reload\".");
                return true;
            }

            config.reloadConfig();

            if (config.isEnableCraft()) {
                makeRecipe();
            } else {
                removeRecipe();
            }

            sender.sendMessage(ChatColor.GREEN + "WireRod configuration was reloaded!");

            return true;

        }

        // wr get [level]
        if (identifier.equalsIgnoreCase("get")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(ChatColor.RED + "This command can only use in game.");
                return true;
            }

            if (!sender.hasPermission("wirerod.get")) {
                sender.sendMessage(ChatColor.RED + "You don't have permission \"wirerod.get\".");
                return true;
            }

            val player = (Player) sender;

            val rawLevel = args.length >= 2 ? args[1] : "";
            val level = Optional.ofNullable(Ints.tryParse(rawLevel));

            giveWirerod(player, level.orElse(config.getDefaultLevel()));

            return true;
        }

        // wr give <player> [level]
        if (identifier.equalsIgnoreCase("give")) {
            if (!sender.hasPermission("wirerod.give")) {
                sender.sendMessage(ChatColor.RED + "You don't have permission \"wirerod.give\".");
                return true;
            }

            if (args.length < 2) {
                sender.sendMessage(ChatColor.RED + "Insufficient arguments.");
                return true;
            }

            val player = getPlayer(args[1]);

            if (!player.isPresent()) {
                sender.sendMessage(ChatColor.RED + "Player " + args[1] + " was not found.");
                return true;
            }

            val rawLevel = args.length >= 3 ? args[2] : "";
            val level = Optional.ofNullable(Ints.tryParse(rawLevel));

            giveWirerod(player.get(), level.orElse(config.getDefaultLevel()));

            return true;
        }

        // otherwise
        return false;
    }

    /**
     * ワイヤーロッドのクラフトレシピを登録する。
     */
    private void makeRecipe() {
        val key = new NamespacedKey(this, DISPLAY_NAME);

        recipe = Optional.of(
            new ShapedRecipe(key, getWirerod(config.getDefaultLevel()))
        );

        val register = recipe.get();

        register.shape("  I", " IS", "I S");
        register.setIngredient('I', Material.IRON_INGOT);
        register.setIngredient('S', Material.STRING);

        getServer().addRecipe(register);
    }

    /**
     * ワイヤーロッドのクラフトレシピを削除する。
     */
    private void removeRecipe() {
        val it = getServer().recipeIterator();

        while (it.hasNext()) {
            val recipe = it.next().getResult();
            val meta = recipe.getItemMeta();

            if (!recipe.hasItemMeta() ||
                !meta.hasDisplayName() ||
                !meta.getDisplayName().equals(DISPLAY_NAME)
            ) {
                continue;
            }

            it.remove();
        }

        recipe = Optional.empty();
    }

    /**
     * プラグイン実装上のワイヤーロッドを取得する。
     *
     * @param level ワイヤーロッドのレベル
     */
    private ItemStack getWirerod(int level) {
        val wirerod = item.clone();

        if (level < 1) {
            level = 1;
        }

        if (level > MAX_LEVEL) {
            level = MAX_LEVEL;
        }

        wirerod.addUnsafeEnchantment(Enchantment.OXYGEN, level);

        return wirerod;
    }

    /**
     * 指定されたプレイヤーにワイヤーロッドを付与する。
     *
     * @param player 付与対象のプレイヤー
     * @param level  ワイヤーロッドのレベル
     */
    private void giveWirerod(@NonNull Player player, int level) {
        player.getInventory().addItem(getWirerod(level));
    }

    /**
     * 指定されたアイテムがワイヤーロッドか判定する。
     *
     * @return ワイヤーロッドなら {@code true}, さもなくば {@code false}
     */
    private boolean isWirerod(ItemStack item) {
        val meta = Optional.ofNullable(item.getItemMeta());

        if (!meta.isPresent()) {
            return false;
        }

        if (item.getType() == Material.AIR) {
            return false;
        }

        if (!meta.get().hasDisplayName()) {
            return false;
        }

        if (!meta.get().getDisplayName().equals(DISPLAY_NAME)) {
            return false;
        }

        if (!item.containsEnchantment(Enchantment.OXYGEN)) {
            return false;
        }

        return true;
    }

    /**
     * Wirerodの針を投げたり、針がかかったときに呼び出されるメソッド
     *
     * @param event
     */
    @EventHandler
    public void onHook(PlayerFishEvent event) {
        val player = event.getPlayer();

        if (!player.hasPermission("wirerod.action")) {
            return;
        }

        val mainHandItem = player.getInventory().getItemInMainHand();
        val offHandItem  = player.getInventory().getItemInOffHand();

        // メインハンドもオフハンドも何も持っていないなら終了
        if (mainHandItem.getType() == Material.AIR && offHandItem.getType() == Material.AIR) {
            return;
        }

        // NOTE: val 使いたい...
        ItemStack wirerod;

        // メインハンドにワイヤーロッドがある
        if (isWirerod(mainHandItem)) {
            wirerod = mainHandItem;
        // オフハンドにワイヤーロッドがある
        } else if (isWirerod(offHandItem)) {
            // メインハンドが釣り竿で、その釣り竿がワイヤーロッドでないなら終了
            if (mainHandItem.getType() == Material.FISHING_ROD) {
                if (isWirerod(mainHandItem)) {
                    wirerod = offHandItem;
                } else {
                    return;
                }
            // メインハンドが釣り竿以外ならオフハンドで発動する
            } else {
                wirerod = offHandItem;
            }
        } else {
            return;
        }

        val hook  = event.getHook();
        val state = event.getState();

        if (state == State.FISHING) {
            // 向いている方向のブロックを取得し、その中にフックをワープさせる
            val target = hookTargetBlockOrLivingEntity(player, hook, config.getWireRange());

            if (target == null) {
                player.sendMessage(ChatColor.RED + "too far!!");
                event.setCancelled(true);
                return;
            }

            // フックにメタデータを入れる
            hook.setMetadata(NAME, new FixedMetadataValue(this, true));

            // 刺さった場所にエフェクトを発生させる
            hook.getWorld().playEffect(hook.getLocation(), Effect.STEP_SOUND, 8);

            return;
        }

        if (
            // 針をひっぱるときの処理
            state == State.CAUGHT_ENTITY ||
            state == State.IN_GROUND ||
            state == State.FAILED_ATTEMPT
        ) {
            if (!hook.hasMetadata(NAME)) {
                return;
            }

            // ひっかかっているのは自分なら、2ダメージ(1ハート)を与える
            val caughtEntity = Optional.ofNullable(event.getCaught());
            if (caughtEntity.isPresent() && caughtEntity.get().equals(player)) {
                player.damage(2F, player);

                return;
            }

            val eLoc = player.getEyeLocation();

            // ロッドと、そのレベルを取得
            val level = wirerod.containsEnchantment(Enchantment.OXYGEN) ?
                        wirerod.getEnchantmentLevel(Enchantment.OXYGEN) :
                        config.getDefaultLevel();

            // 針との距離と方向を調べる
            val baseLoc = player.getLocation();
            val hookLoc = hook.getLocation();
            val vector  = hook.getLocation().subtract(baseLoc).toVector().normalize();

            // 針との距離で、飛び出す力を算出する
            val bonusRatio = config.getDistanceBonusRatio();
            val hookDistance = hookLoc.distance(baseLoc);
            double power = level * ((hookDistance / 30.0 * bonusRatio + 1.0)) / 2;

            if (power > 10.0) {
                power = 10.0;
            }

            // 飛翔
            player.setVelocity(vector.multiply(power));

            // 落下ダメージ保護を加える
            if (config.isProtectFallDamage()) {
                player.setMetadata(PROTECT_FALL_META_NAME, new FixedMetadataValue(this, true));
            }

            // エフェクト
            player.getWorld().playEffect(eLoc, Effect.POTION_BREAK, 22);
            player.getWorld().playEffect(eLoc, Effect.POTION_BREAK, 22);
        }
    }

    /**
     * プレイヤーが向いている方向にあるブロックまたはLivingEntityを取得し、釣り針をそこに移動する。
     *
     * @param player プレイヤー
     * @param hook   釣り針
     * @param range  取得する最大距離、140以上を指定しないこと
     *
     * @return プレイヤーが向いている方向にあるブロックまたはLivingEntityのLocation、 取得できない場合はnullがかえされる
     */
    private static Location hookTargetBlockOrLivingEntity(Player player, FishHook hook, int range) {
        // ターゲット先周辺のエンティティを取得する
        val center = player.getLocation().clone();
        val halfrange = (double) range / 2.0;

        center.add(center.getDirection().multiply(halfrange));

        val orb = center.getWorld().spawnEntity(center, EntityType.EXPERIENCE_ORB);

        // FIXME: Stream.map() を使えばより賢く書けるはず 今は Stream.forEach()
        val targets = new ArrayList<Entity>();
        orb.getNearbyEntities(halfrange, range, halfrange).forEach(entity -> {
            if (entity instanceof LivingEntity && !player.equals(entity)) {
                targets.add(entity);
                return;
            }

            if (entity instanceof ComplexLivingEntity) {
                targets.addAll(((ComplexLivingEntity) entity).getParts());
            }
        });

        orb.remove();

        // 視線の先にあるブロックを取得する
        val it = new BlockIterator(player, range);

        while (it.hasNext()) {
            val block = it.next();

            if (block.getType() != Material.AIR) {
                // ブロックが見つかった、針を中にワープさせる
                val location = block.getLocation();
                location.add(0.5, 0.5, 0.5);
                hook.teleport(location);

                return location;
            }

            // 位置が一致するLivingEntityがないか探す
            for (val entity : targets) {
                val location = entity.getLocation();

                if (block.getLocation().distanceSquared(entity.getLocation()) <= 4.0) {
                    // LivingEntityが見つかった、針を載せる
                    hook.teleport(location);
                    entity.addPassenger(hook);

                    if (entity instanceof LivingEntity) {
                        ((LivingEntity) entity).damage(0F, player);
                    }

                    if (entity instanceof ComplexEntityPart) {
                        ((ComplexEntityPart) entity).getParent().damage(0F, player);
                    }

                    return location;
                }
            }
        }

        // FIXME: Nullable
        return null;
    }

    /**
     * エンティティがダメージを受けたときのイベント
     *
     * @param event
     */
    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        // プレイヤーの被ダメージイベントで、落下ダメージで、
        // ダメージ保護用のメタデータを持っているなら、ダメージから保護する
        if (
            event.getEntity() instanceof Player &&
            event.getCause() == DamageCause.FALL &&
            event.getEntity().hasMetadata(PROTECT_FALL_META_NAME)
        ) {
            event.setCancelled(true);
            event.getEntity().removeMetadata(PROTECT_FALL_META_NAME, this);
        }
    }

    /**
     * 指定した名前のプレイヤーを取得する
     *
     * @param name プレイヤー名
     * @return プレイヤー
     */
    private static Optional<Player> getPlayer(String name) {
        return Optional.ofNullable(Bukkit.getPlayerExact(name));
    }

    /**
     * このプラグインのjarファイルを返す
     *
     * @return
     */
    File getJarFile() {
        return instance.getFile();
    }
}
