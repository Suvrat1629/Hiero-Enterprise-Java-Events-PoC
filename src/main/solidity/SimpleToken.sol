// SPDX-License-Identifier: Apache-2.0
pragma solidity ^0.8.20;

/**
 * @title SimpleToken
 * @notice A minimal ERC-20-like token contract used to demonstrate event observation
 *         via the hiero-enterprise-java Events API.
 *
 * @dev This contract deliberately emits a variety of event types so that the Java
 *      event observation API can be tested against a realistic set of scenarios:
 *      - Transfer: indexed `from` and `to` addresses (topics[1], topics[2])
 *      - Approval: indexed `owner` and `spender` addresses
 *      - Mint:     indexed `to` address, uint256 `amount` in data
 *      - PriceUpdated: two indexed uint256 values
 *
 *      Deploying this contract to Hiero testnet via hiero-enterprise-java's
 *      SmartContractClient and then observing its events demonstrates the full
 *      end-to-end flow proposed by this PoC.
 *
 * Interaction example (Java):
 *
 *   ContractId id = smartContractClient.createContract(pathToBytecode);
 *   observer.subscribeToEvent(id.toString(), EventTopicDecoder.TRANSFER_EVENT_TOPIC, log -> {
 *       String from  = EventTopicDecoder.decodeAddress(log.getTopics().get(1));
 *       String to    = EventTopicDecoder.decodeAddress(log.getTopics().get(2));
 *       BigInteger v = EventTopicDecoder.decodeUint256FromData(log.getData(), 0);
 *       System.out.printf("Transfer: %s -> %s, amount=%s HBAR-units%n", from, to, v);
 *   });
 *   smartContractClient.callContractFunction(id.toString(), "transfer",
 *       ContractParam.address(recipientAddress),
 *       ContractParam.uint256(1_000_000L));
 */
contract SimpleToken {

    // ── State ────────────────────────────────────────────────────────────────

    string  public name;
    string  public symbol;
    uint8   public decimals;
    uint256 public totalSupply;
    uint256 public tokenPrice; // price in smallest HBAR unit (tinybar)

    mapping(address => uint256)                     public balanceOf;
    mapping(address => mapping(address => uint256)) public allowance;

    address public owner;

    // ── Events ───────────────────────────────────────────────────────────────

    /**
     * @dev Emitted on every token transfer, including mints (from == address(0))
     *      and burns (to == address(0)).
     *
     *      topics[0] = keccak256("Transfer(address,address,uint256)")
     *      topics[1] = from  (indexed address, 32-byte ABI-encoded)
     *      topics[2] = to    (indexed address, 32-byte ABI-encoded)
     *      data      = ABI-encoded uint256 value
     */
    event Transfer(address indexed from, address indexed to, uint256 value);

    /**
     * @dev Emitted when an owner approves a spender.
     *
     *      topics[0] = keccak256("Approval(address,address,uint256)")
     *      topics[1] = owner   (indexed)
     *      topics[2] = spender (indexed)
     *      data      = ABI-encoded uint256 amount
     */
    event Approval(address indexed owner, address indexed spender, uint256 value);

    /**
     * @dev Emitted when new tokens are minted.
     *
     *      topics[0] = keccak256("Mint(address,uint256)")
     *      topics[1] = to     (indexed)
     *      data      = ABI-encoded uint256 amount
     *
     *      Note: A Transfer(address(0), to, amount) is also emitted per ERC-20 convention.
     */
    event Mint(address indexed to, uint256 amount);

    /**
     * @dev Emitted when the contract owner updates the token price.
     *
     *      topics[0] = keccak256("PriceUpdated(uint256,uint256,address)")
     *      topics[1] = oldPrice (indexed uint256)
     *      topics[2] = newPrice (indexed uint256)
     *      data      = ABI-encoded address updatedBy
     */
    event PriceUpdated(uint256 indexed oldPrice, uint256 indexed newPrice, address updatedBy);

    // ── Constructor ──────────────────────────────────────────────────────────

    constructor(
        string memory _name,
        string memory _symbol,
        uint8 _decimals,
        uint256 _initialSupply,
        uint256 _initialPrice
    ) {
        name        = _name;
        symbol      = _symbol;
        decimals    = _decimals;
        owner       = msg.sender;
        tokenPrice  = _initialPrice;

        _mint(msg.sender, _initialSupply);
    }

    // ── External functions ───────────────────────────────────────────────────

    /**
     * @notice Transfer `value` tokens from the caller to `to`.
     * @dev Emits a {Transfer} event.
     */
    function transfer(address to, uint256 value) external returns (bool) {
        _transfer(msg.sender, to, value);
        return true;
    }

    /**
     * @notice Allow `spender` to spend up to `value` tokens on behalf of the caller.
     * @dev Emits an {Approval} event.
     */
    function approve(address spender, uint256 value) external returns (bool) {
        allowance[msg.sender][spender] = value;
        emit Approval(msg.sender, spender, value);
        return true;
    }

    /**
     * @notice Transfer `value` tokens from `from` to `to` using the allowance mechanism.
     * @dev Emits a {Transfer} event.
     */
    function transferFrom(address from, address to, uint256 value) external returns (bool) {
        uint256 allowed = allowance[from][msg.sender];
        require(allowed >= value, "SimpleToken: allowance exceeded");
        allowance[from][msg.sender] = allowed - value;
        _transfer(from, to, value);
        return true;
    }

    /**
     * @notice Mint `amount` tokens to `to`. Only callable by the contract owner.
     * @dev Emits both a {Mint} event and a {Transfer} event (from address(0)).
     */
    function mint(address to, uint256 amount) external {
        require(msg.sender == owner, "SimpleToken: only owner can mint");
        _mint(to, amount);
    }

    /**
     * @notice Update the token price. Only callable by the contract owner.
     * @dev Emits a {PriceUpdated} event.
     */
    function updatePrice(uint256 newPrice) external {
        require(msg.sender == owner, "SimpleToken: only owner can update price");
        uint256 oldPrice = tokenPrice;
        tokenPrice = newPrice;
        emit PriceUpdated(oldPrice, newPrice, msg.sender);
    }

    // ── Internal ─────────────────────────────────────────────────────────────

    function _transfer(address from, address to, uint256 value) internal {
        require(from != address(0), "SimpleToken: transfer from zero address");
        require(to   != address(0), "SimpleToken: transfer to zero address");
        require(balanceOf[from] >= value, "SimpleToken: insufficient balance");

        balanceOf[from] -= value;
        balanceOf[to]   += value;
        emit Transfer(from, to, value);
    }

    function _mint(address to, uint256 amount) internal {
        require(to != address(0), "SimpleToken: mint to zero address");
        totalSupply    += amount;
        balanceOf[to] += amount;
        emit Mint(to, amount);
        emit Transfer(address(0), to, amount);
    }
}
