#!/usr/bin/env bash
# Command OS archiso profile definition.
iso_name="command"
iso_label="COMMAND_$(date --date="@${SOURCE_DATE_EPOCH:-$(date +%s)}" +%Y%m)"
iso_publisher="Command OS"
iso_application="Command ASCII CLI OS"
iso_version="1.0.0"
install_dir="command"
bootmodes=('uefi-x64.grub')
pacman_conf="pacman.conf"
airootfs_image_type="squashfs"
airootfs_image_tool_options=('-comp' 'xz' '-Xbcj' 'x86' '-b' '1M' '-Xdict-size' '1M')
bootstrap_tarball_compression=('zstd' '-c' '-T0' '--auto-threads=logical' '--long' '-19')
file_permissions=(
  ["/etc/shadow"]="0:0:400"
  ["/root"]="0:0:750"
)
