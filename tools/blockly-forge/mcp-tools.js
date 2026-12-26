/* The tools of the MCP server in the IDEA plugin, done by mcp.js. The plugin reads the JSON after "=". */
window.MCP_TOOLS =
[
 {
  "name": "search_blocks",
  "description": "Finds Blockly blocks for Forge 1.20.1 mod code. Call this before building anything, one idea at a time (\"teleport\", \"health\", \"LivingHurt\"). Without a query it lists the groups. Answers type, text and group of each block.",
  "annotations": {"readOnlyHint": true},
  "inputSchema": {"type": "object", "properties": {
   "query": {"type": "string", "description": "Words that must all occur in the block, its group or its tooltip."},
   "group": {"type": "string", "description": "Only blocks of this group, like \"Entity procedures\"."},
   "limit": {"type": "integer", "description": "Most blocks to answer, 25 by default."}
  }}
 },
 {
  "name": "describe_blocks",
  "description": "Fields (with their choices), inputs (with the kinds they accept) and what each block gives. Call it for every block type you use for the first time.",
  "annotations": {"readOnlyHint": true},
  "inputSchema": {"type": "object", "properties": {
   "types": {"type": "array", "items": {"type": "string"}, "description": "Block types, at most 20."}
  }, "required": ["types"]}
 },
 {
  "name": "read_class",
  "description": "Java of a class of the mod as it is now, its members, and its problems. Without a name: the classes of the mod.",
  "annotations": {"readOnlyHint": true},
  "inputSchema": {"type": "object", "properties": {
   "name": {"type": "string", "description": "Class name, like TorchPickupHandler."}
  }}
 },
 {
  "name": "make_class",
  "description": "Makes a new class out of blocks and shows it to the user as a draft; the user saves it. Members are events (forge_event_handler), functions (forge_function), commands (forge_command). A block is {\"type\", \"fields\": {NAME: value}, \"inputs\": {NAME: block, or a list of blocks for a \"blocks\" input}}. Example member: {\"type\":\"forge_event_handler\",\"fields\":{\"EVENT\":\"PlayerEvent.PlayerLoggedInEvent\"},\"inputs\":{\"DO\":[{\"type\":\"forge_send_message\",\"fields\":{\"MODE\":\"KEY\",\"TEXT\":\"message.susu609.welcome\"}}]}}. Inputs you leave out keep their default. Keep to the project's template: one topic per class, a thin event that checks and calls a function (forge_call), one job per function. Where no block fits, use java_code (statement) or java_code_get (value) with field CODE, and propose a block with suggest_block. Nothing is made while the answer lists errors.",
  "inputSchema": {"type": "object", "properties": {
   "name": {"type": "string"},
   "package": {"type": "string", "description": "Like net.susu609.the8dungeon.event, which is the default."},
   "members": {"type": "array", "items": {"type": "object"}}
  }, "required": ["name", "members"]}
 },
 {
  "name": "add_blocks",
  "description": "Adds blocks to an existing class or draft; the user sees it at once and can undo it. With \"function\": statements into that event or function. Without: members into the class. Same block format as make_class.",
  "inputSchema": {"type": "object", "properties": {
   "class": {"type": "string"},
   "function": {"type": "string", "description": "Method name of the event or function, like onRightClickBlock."},
   "at": {"type": "string", "enum": ["start", "end"], "description": "Where in the function; end by default."},
   "blocks": {"type": "array", "items": {"type": "object"}}
  }, "required": ["class", "blocks"]}
 },
 {
  "name": "suggest_block",
  "description": "Proposes a new block when the existing ones cannot say something, or only with java_code. The user adds or discards it in the page; until then it cannot be used. Search first, and make it general enough to use again. In code: ${input$x} for a value arg, ${field$x} for text, number and choice args, ${statement$x} alone on its line for a blocks arg; also opt.toInt(input$x), opt.toFloat(input$x), toBlockPos(input$x,input$y,input$z), mappedMCItemToItemStackCode(input$x,1), mappedMCItemToItem(input$x), mappedBlockToBlockStateCode(input$x). Values of kind Number are doubles; MCItem and MCItemBlock need the mapped… helpers. The names entity, world, x, y, z are the event's own (world is a LevelAccessor). ResourceLocation only by ResourceLocation.fromNamespaceAndPath.",
  "inputSchema": {"type": "object", "properties": {
   "type": {"type": "string", "description": "Like my_launch_player."},
   "text": {"type": "string", "description": "What the block says, with %1 %2 for the args in order: \"launch %1 up with force %2\"."},
   "kind": {"type": "string", "enum": ["statement", "value"]},
   "gives": {"type": "string", "description": "For a value: Number, Boolean, String, Entity, MCItem, MCItemBlock, Direction, Vector or DamageSource."},
   "args": {"type": "array", "items": {"type": "object", "properties": {
    "name": {"type": "string"},
    "is": {"type": "string", "enum": ["value", "text", "number", "choice", "blocks"]},
    "accepts": {"type": "string", "description": "For a value: its kind, as in gives."},
    "options": {"type": "array", "description": "For a choice: words, or [shown, value] pairs."},
    "default": {}
   }, "required": ["name", "is"]}},
   "code": {"type": "string", "description": "Java for Forge 1.20.1. A value: one expression."},
   "imports": {"type": "array", "items": {"type": "string"}, "description": "Full names of the classes the code uses."},
   "colour": {"type": "integer", "description": "Hue, 0 to 360."},
   "tip": {"type": "string", "description": "Tooltip."},
   "why": {"type": "string", "description": "For the user, in their language: what cannot be done without it."}
  }, "required": ["type", "text", "kind", "args", "code", "why"]}
 }
]
